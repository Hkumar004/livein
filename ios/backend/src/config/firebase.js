"use strict";

/**
 * Firebase Admin initialization.
 * Single place for admin SDK; must be called once before any DB/messaging use.
 * @module config/firebase
 */

const admin = require("firebase-admin");

if (!admin.apps.length) {
  admin.initializeApp();
}

const db = admin.database();
const messaging = admin.messaging();

module.exports = {
  admin,
  db,
  messaging,
};
