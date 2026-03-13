"use strict";

/**
 * Shared constants and DB path prefixes.
 * No hardcoded secrets; use config for keys.
 * @module config/constants
 */

const DB_PATHS = {
  MESS_SUBSCRIPTIONS: "mess_subscriptions",
  USER_TOKENS: "user_tokens",
  NOTIFICATION_QUEUE: "notification_queue",
  INSTANT_FOOD_ORDERS: "instant_food_orders",
  INSTANT_FOOD_BROADCAST_QUEUE: "instant_food_broadcast_queue",
  INSTANT_FOOD_HOMEMAKER_ORDERS: "instant_food_homemaker_orders",
  INSTANT_FOOD_DELIVERY_ORDERS: "instant_food_delivery_orders",
  INSTANT_ORDERS_BY_USER: "instant_orders_by_user",
  INSTANT_ORDERS_BY_SOCIETY: "instant_orders_by_society",
  INSTANT_NOTIFICATION_QUEUE: "instant_notification_queue",
  INSTANT_FOOD_DELIVERY_STATUS: "instant_food_delivery_status",
  INSTANT_FOOD_HOMEMAKER_STATUS: "instant_food_homemaker_status",
};

const ORDER_STATUS = {
  BROADCASTING: "broadcasting",
  ACCEPTED: "accepted",
  COOKING: "cooking",
  READY_FOR_DELIVERY: "ready_for_delivery",
  ASSIGNED_TO_DELIVERY: "assigned_to_delivery",
  PICKED_UP: "picked_up",
  DELIVERED: "delivered",
  CANCELLED: "cancelled",
};

const PAYMENT_STATUS = {
  PENDING: "pending",
  PAID: "paid",
  FAILED: "failed",
};

module.exports = {
  DB_PATHS,
  ORDER_STATUS,
  PAYMENT_STATUS,
};
