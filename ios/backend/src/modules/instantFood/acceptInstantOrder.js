"use strict";

/**
 * Accept Instant Food order (homemaker). Transaction: lock order, update, remove from broadcast, add to homemaker index, queue notification.
 * Input: { orderId, homemakerUid }. Validates order is broadcasting and society matches.
 * @module modules/instantFood/acceptInstantOrder
 */

const { admin, db } = require("../../config/firebase");
const { DB_PATHS, ORDER_STATUS } = require("../../config/constants");
const { queueBroadcastNotification } = require("../notifications/sendBroadcastNotification");
const { throwHttpsError, logError, logInfo } = require("../../core/errorHandler");

/**
 * Accept order in a transaction: validate status, set acceptedBy, remove from broadcast, add to homemaker index, queue notification.
 * @param {string} orderId
 * @param {string} homemakerUid
 * @param {string} societyId - from order (for broadcast queue path)
 * @returns {Promise<{ success: true }>}
 */
const EXPECTED_BROADCASTING = String(ORDER_STATUS.BROADCASTING).toLowerCase();

async function acceptInstantOrder(orderId, homemakerUid, societyId) {
  try {
    // STEP 1 — Function Entry
    console.log("[ACCEPT_ORDER] FUNCTION_START:", JSON.stringify({
      orderId,
      homemakerUid,
      requestTimestamp: Date.now(),
      environment: process.env.GCLOUD_PROJECT || "(not set)",
    }));

    const orderRef = admin.database().ref(`instant_food_orders/${orderId}`);
    const broadcastRef = db.ref(`${DB_PATHS.INSTANT_FOOD_BROADCAST_QUEUE}/${societyId}/${orderId}`);
    const homemakerIndexRef = db.ref(`${DB_PATHS.INSTANT_FOOD_HOMEMAKER_ORDERS}/${homemakerUid}/${orderId}`);

    // STEP 2 — Database Reference
    const dbPath = `instant_food_orders/${orderId}`;
    console.log("[ACCEPT_ORDER] DB_URL:", admin.app().options.databaseURL || "(not set)");
    console.log("[ACCEPT_ORDER] ORDER_REF_TOSTRING:", typeof orderRef.toString === "function" ? orderRef.toString() : "(no toString)");
    console.log("[ACCEPT_ORDER] DB_PATH:", dbPath);

    // STEP 3 — Pre-Transaction Debug Read (RTDB uses .once("value"), not .get())
    const debugSnap = await orderRef.once("value");
    console.log("[ACCEPT_ORDER] PRE_TRANSACTION_EXISTS:", debugSnap.exists());
    console.log("[ACCEPT_ORDER] PRE_TRANSACTION_DATA:", JSON.stringify(debugSnap.val()));

    // STEP 4 — Transaction Start
    console.log("[ACCEPT_ORDER] STARTING_TRANSACTION");

    const result = await orderRef.transaction((current) => {
      // STEP 5 — Transaction Callback Logging
      console.log("[ACCEPT_ORDER] TRANSACTION_INPUT:", JSON.stringify(current));
      console.log("[ACCEPT_ORDER] TRANSACTION_INPUT_TYPEOF:", typeof current);
      console.log("[ACCEPT_ORDER] TRANSACTION_INPUT_ORDER_STATUS:", current && current.orderStatus);

      // Retry-safe: when current is null/undefined (e.g. empty local cache), return current so
      // Firebase re-runs the callback with server state instead of aborting (returning undefined).
      if (current == null) {
        console.log("[ACCEPT_ORDER] EMPTY_STATE_RETRY");
        return current;
      }

      const status = String(current.orderStatus || "").trim().toLowerCase();

      // Do not abort with undefined; return current so we don't accidentally delete the node.
      if (status !== "broadcasting") {
        console.log("[ACCEPT_ORDER] ALREADY_ACCEPTED");
        return current;
      }

      // STEP 7 — Transaction Update
      const now = Date.now();
      console.log("[ACCEPT_ORDER] TRANSACTION_ACCEPTING_ORDER:", JSON.stringify({
        orderId,
        homemakerUid,
        timestamp: now,
      }));

      return {
        ...current,
        orderStatus: "accepted",
        acceptedBy: homemakerUid,
        timestamps: {
          ...(current.timestamps || {}),
          acceptedAt: now
        },
        updatedAt: now
      };
    });

    // STEP 8 — Transaction Result
    console.log("[ACCEPT_ORDER] TRANSACTION_COMMITTED:", result.committed);
    console.log("[ACCEPT_ORDER] TRANSACTION_SNAPSHOT:", JSON.stringify(result.snapshot && result.snapshot.val()));

    logInfo("acceptInstantOrder", "transaction_result", {
      orderId,
      committed: result.committed,
      snapshotExists: result.snapshot && result.snapshot.exists(),
    });

    if (!result.committed) {
      const afterSnap = await orderRef.once("value");
      const afterOrder = afterSnap.val();
      if (!afterOrder) {
        logInfo("acceptInstantOrder", "transaction_aborted", {
          orderId,
          homemakerUid,
          societyId,
          actualOrderStatus: "missing",
          detail: "order_not_found_after_abort",
        });
        const err = new Error("Order not found");
        err.code = "not-found";
        throw err;
      }
      const actualStatus = afterOrder.orderStatus != null ? String(afterOrder.orderStatus).trim().toLowerCase() : "(missing)";
      const acceptedBy = afterOrder.acceptedBy || null;
      logInfo("acceptInstantOrder", "transaction_aborted", {
        orderId,
        homemakerUid,
        societyId,
        actualOrderStatus: actualStatus,
        acceptedBy,
        reason: acceptedBy === homemakerUid ? "already_accepted_by_same_user" : "already_taken",
      });
      if (acceptedBy === homemakerUid) {
        logInfo("acceptInstantOrder", "idempotent_success", { orderId, homemakerUid });
        return { success: true };
      }
      const err = new Error("Order already taken");
      err.code = "failed-precondition";
      throw err;
    }

    // STEP 9 — Queue Removal
    console.log("[ACCEPT_ORDER] REMOVING_BROADCAST_QUEUE_ENTRY:", JSON.stringify({ societyId, orderId }));
    logInfo("acceptInstantOrder", "post_commit_remove_broadcast", { orderId, societyId });
    await broadcastRef.remove();

    // STEP 10 — Homemaker Index Write
    console.log("[ACCEPT_ORDER] ADDING_HOMEMAKER_INDEX:", JSON.stringify({ homemakerUid, orderId }));
    logInfo("acceptInstantOrder", "post_commit_set_homemaker_index", { orderId, homemakerUid });
    await homemakerIndexRef.set(true);

    logInfo("acceptInstantOrder", "state_transition", {
      orderId,
      uid: homemakerUid,
      societyId,
      previousStatus: ORDER_STATUS.BROADCASTING,
      newStatus: ORDER_STATUS.ACCEPTED,
    });

    // STEP 11 — Notification Trigger
    console.log("[ACCEPT_ORDER] SENDING_ORDER_ACCEPTED_NOTIFICATION");
    await queueBroadcastNotification({
      type: "broadcast",
      orderId,
      societyId,
      targetRole: "homemaker",
      targetUserId: null,
      title: "Order accepted",
      body: "Your Instant Food order has been accepted.",
      data: { orderId, societyId },
    });

    // STEP 12 — Final Success
    console.log("[ACCEPT_ORDER] SUCCESS_ORDER_ACCEPTED");
    return { success: true };
  } catch (err) {
    // STEP 13 — Error Handling
    console.log("[ACCEPT_ORDER] ERROR:", JSON.stringify({
      message: err && err.message,
      stack: err && err.stack,
    }));
    logError("acceptInstantOrder", err, { uid: null, orderId });
    throw err;
  }
}

/**
 * Callable entry. Fetches order to get societyId, then runs accept.
 * @param {object} request - { auth, data: { orderId } }
 */
async function handleAcceptInstantOrder(request) {
  const uid = request?.auth?.uid;
  const orderId = request?.data?.orderId ? String(request.data.orderId).trim() : "";
  logInfo("acceptInstantOrder", "invoked", { uid: uid || null, orderId });
  try {
    if (!uid) throw new Error("User must be logged in");
    if (!orderId) throw new Error("orderId is required");

    const orderSnap = await db.ref(`${DB_PATHS.INSTANT_FOOD_ORDERS}/${orderId}`).once("value");
    const order = orderSnap.val();
    if (!order) {
      logInfo("acceptInstantOrder", "precheck", { orderId, uid, result: "order_not_found" });
      throw new Error("Order not found");
    }
    const status = String(order.orderStatus || "").trim().toLowerCase();
    if (status !== EXPECTED_BROADCASTING) {
      logInfo("acceptInstantOrder", "precheck_reject", {
        orderId,
        uid,
        rawOrderStatus: order.orderStatus,
        normalizedStatus: status,
        expectedStatus: EXPECTED_BROADCASTING,
        acceptedBy: order.acceptedBy || null,
      });
      const err = new Error("Order already taken");
      err.code = "failed-precondition";
      throw err;
    }
    logInfo("acceptInstantOrder", "precheck_ok", { orderId, uid, societyId: order.societyId });

    const result = await acceptInstantOrder(orderId, uid, order.societyId);
    logInfo("acceptInstantOrder", "success", { uid, orderId, societyId: order.societyId });
    return result;
  } catch (err) {
    logError("acceptInstantOrder", err, { uid: request?.auth?.uid, orderId });
    throwHttpsError(err);
  }
}

module.exports = {
  acceptInstantOrder,
  handleAcceptInstantOrder,
};
