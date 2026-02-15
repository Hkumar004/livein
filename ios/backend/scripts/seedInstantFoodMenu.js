"use strict";

/**
 * One-time seed script: downloads 5 dummy food images, uploads to Firebase Storage,
 * and writes 5 instant food menu items to Realtime DB at instant_food_menu/{societyId}/{itemId}.
 *
 * Run from backend root: node scripts/seedInstantFoodMenu.js [societyId]
 *
 * Local run: set DATABASE_URL to your Realtime Database URL (e.g. https://YOUR_PROJECT.firebaseio.com)
 * and ensure Firebase Admin credentials (e.g. GOOGLE_APPLICATION_CREDENTIALS):
 *   DATABASE_URL=https://YOUR_PROJECT.firebaseio.com node scripts/seedInstantFoodMenu.js [societyId]
 */

const admin = require("firebase-admin");

let db;
let adminRef;
if (process.env.DATABASE_URL) {
  if (!admin.apps.length) {
    const opts = { databaseURL: process.env.DATABASE_URL };
    if (process.env.STORAGE_BUCKET) opts.storageBucket = process.env.STORAGE_BUCKET;
    admin.initializeApp(opts);
  }
  adminRef = admin;
  db = adminRef.database();
} else {
  const firebaseConfig = require("../src/config/firebase");
  adminRef = firebaseConfig.admin;
  db = firebaseConfig.db;
}

const DEFAULT_SOCIETY_ID = "default_society";
const STORAGE_PREFIX = "instant_food_menu";
const DB_MENU_PATH = "instant_food_menu";

const MENU_ITEMS = [
  {
    itemId: "dal_rice",
    name: "Dal Rice",
    description: "Classic Indian dal with steamed rice",
    category: "Main",
    price: 80,
    preparationTimeMinutes: 15,
    imageUrlPlaceholder: "https://picsum.photos/id/292/400/300",
  },
  {
    itemId: "pav_bhaji",
    name: "Pav Bhaji",
    description: "Spiced vegetable mash with buttered pav",
    category: "Snacks",
    price: 60,
    preparationTimeMinutes: 20,
    imageUrlPlaceholder: "https://picsum.photos/id/312/400/300",
  },
  {
    itemId: "chole_bhature",
    name: "Chole Bhature",
    description: "Chickpea curry with fluffy bhatura",
    category: "Main",
    price: 100,
    preparationTimeMinutes: 25,
    imageUrlPlaceholder: "https://picsum.photos/id/488/400/300",
  },
  {
    itemId: "masala_chai",
    name: "Masala Chai",
    description: "Indian spiced tea with milk",
    category: "Beverages",
    price: 20,
    preparationTimeMinutes: 5,
    imageUrlPlaceholder: "https://picsum.photos/id/429/400/300",
  },
  {
    itemId: "veg_biryani",
    name: "Veg Biryani",
    description: "Fragrant rice with mixed vegetables",
    category: "Main",
    price: 120,
    preparationTimeMinutes: 30,
    imageUrlPlaceholder: "https://picsum.photos/id/108/400/300",
  },
];

/**
 * Download image from URL to Buffer. Uses Node fetch (Node 18+).
 * @param {string} url
 * @returns {Promise<Buffer|null>}
 */
async function downloadImage(url) {
  try {
    const res = await fetch(url, { redirect: "follow" });
    if (!res.ok) return null;
    const arrayBuffer = await res.arrayBuffer();
    return Buffer.from(arrayBuffer);
  } catch (err) {
    console.warn("Download failed for", url, err.message);
    return null;
  }
}

/**
 * Upload buffer to Firebase Storage and return a long-lived signed URL.
 * @param {import("firebase-admin").storage.Storage} storage
 * @param {string} societyId
 * @param {string} itemId
 * @param {Buffer} buffer
 * @returns {Promise<string>} URL or ""
 */
async function uploadAndGetUrl(storage, societyId, itemId, buffer) {
  const bucket = storage.bucket();
  const path = `${STORAGE_PREFIX}/${societyId}/${itemId}.jpg`;
  const file = bucket.file(path);
  try {
    await file.save(buffer, {
      metadata: { contentType: "image/jpeg" },
    });
    const sevenDaysMs = 7 * 24 * 60 * 60 * 1000;
    const expires = new Date(Date.now() + sevenDaysMs);
    const [url] = await file.getSignedUrl({
      version: "v4",
      action: "read",
      expires,
    });
    return url || "";
  } catch (err) {
    console.warn("Upload failed for", path, err.message);
    return "";
  }
}

async function main() {
  const societyId = process.argv[2]?.trim() || DEFAULT_SOCIETY_ID;
  if (process.argv[2] === undefined) {
    console.log(
      "Using societyId: " +
        DEFAULT_SOCIETY_ID +
        ". Ensure your test user's societyId matches, or run with: node scripts/seedInstantFoodMenu.js <your_society_id>"
    );
  }

  const storage = adminRef.storage();
  const now = Date.now();

  for (const item of MENU_ITEMS) {
    let imageUrl = "";
    const buffer = await downloadImage(item.imageUrlPlaceholder);
    if (buffer && buffer.length > 0) {
      imageUrl = await uploadAndGetUrl(storage, societyId, item.itemId, buffer);
    }
    if (!imageUrl) {
      imageUrl = item.imageUrlPlaceholder;
      console.warn("Upload skipped for", item.itemId, "- using placeholder image URL.");
    }

    const value = {
      name: item.name,
      description: item.description,
      category: item.category,
      imageUrl,
      price: item.price,
      isAvailable: true,
      preparationTimeMinutes: item.preparationTimeMinutes,
      createdAt: now,
      updatedAt: now,
    };

    await db.ref(DB_MENU_PATH).child(societyId).child(item.itemId).set(value);
    console.log("Seeded", item.itemId, item.name);
  }

  console.log("Done. 5 items seeded for societyId:", societyId);
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
