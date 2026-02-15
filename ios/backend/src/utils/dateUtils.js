"use strict";

/**
 * Date and timestamp helpers.
 * @module utils/dateUtils
 */

/**
 * ISO8601 string for now.
 * @returns {string}
 */
function nowISO() {
  return new Date().toISOString();
}

/**
 * Server timestamp for Realtime DB (use admin.database.ServerValue.TIMESTAMP in writes).
 * @returns {number}
 */
function nowMillis() {
  return Date.now();
}

module.exports = {
  nowISO,
  nowMillis,
};
