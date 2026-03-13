"use strict";

async function runTransaction(ref, updateFn) {
  return ref.transaction(updateFn);
}

module.exports = {
  runTransaction,
};
