"use strict";

/**
 * Mess module route exports. Wire callables to mess handlers.
 * Razorpay keys from 2nd gen params so payment works after deploy.
 * @module routes/messRoutes
 */

const { onCall } = require("firebase-functions/v2/https");
const { requireAuth } = require("../middleware/requireAuth");
const { handleVerifyMessPayment } = require("../modules/mess/verifyMessPayment");
const { razorpayParamSecrets, getRazorpayConfigFromParams } = require("../config/razorpayParams");

// Same name as Android (deployed) so behaviour is identical when redeployed
exports.verifyRazorpayPaymentV2 = onCall(
  { region: "us-central1", secrets: razorpayParamSecrets },
  requireAuth((request) => {
    const cfg = getRazorpayConfigFromParams();
    return handleVerifyMessPayment(request, cfg);
  })
);
