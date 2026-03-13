"use strict";

const admin = require("firebase-admin");

if (!admin.apps.length) {
  admin.initializeApp({
    databaseURL: "https://live-in-project-dc7bd-default-rtdb.firebaseio.com"
  });
}

const db = admin.database();

module.exports = {
  admin,
  db
};
