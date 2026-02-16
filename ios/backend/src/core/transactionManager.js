"use strict";

/**
 * Reusable transaction wrapper for Realtime Database.
 * Use for accept-instant-order and any multi-path atomic updates.
 * @module core/transactionManager
 */

const { db } = require("../config/firebase");

/**
 * Run a Realtime DB transaction. Updater receives current data and returns new value or undefined to abort.
 * @param {import('firebase-admin').database.Reference} ref - Root ref for the transaction.
 * @param {function(object): object | undefined} updater - (current) => newValue or undefined to abort.
 * @returns {Promise<import('firebase-admin').database.TransactionResult>}
 */
async function runTransaction(ref, updater) {
  return ref.transaction(updater);
}

module.exports = {
  runTransaction,
  db,
};
