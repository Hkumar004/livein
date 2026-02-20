# Live-In Backend — Firebase Cloud Functions

**This repo is the single canonical backend** for Live-In (Firebase Cloud Functions). Deploy from here; used by iOS and Android apps.

Modular, production-ready Cloud Functions (payment, mess, instant food, notifications).

## Structure

```
Live in Backned Firebase/   (this repo)
├── index.js                 # Exports only; no business logic
├── package.json
├── README.md
├── scripts/                 # One-off scripts (e.g. seed Instant Food menu)
│   └── seedInstantFoodMenu.js
└── src/
    ├── config/              # Firebase, env, constants
    │   ├── firebase.js
    │   ├── environment.js
    │   └── constants.js
    ├── core/                # Response, errors, transactions
    │   ├── responseBuilder.js
    │   ├── errorHandler.js
    │   └── transactionManager.js
    ├── utils/               # Validation, society, order helpers
    │   ├── dateUtils.js
    │   ├── validationUtils.js
    │   ├── societyUtils.js
    │   └── orderUtils.js
    ├── middleware/          # Auth, role, society
    │   ├── requireAuth.js
    │   ├── requireRole.js
    │   └── requireSociety.js
    ├── modules/
    │   ├── payment/         # Razorpay create, verify, refund
    │   ├── mess/            # Mess subscription verify + write
    │   ├── instantFood/     # Create, accept, cooking, delivery, cancel
    │   ├── notifications/   # processNotificationQueue, broadcast, delivery
    │   └── delivery/        # Placeholder for shared delivery logic
    └── routes/              # Wire triggers to modules
        ├── paymentRoutes.js
        ├── messRoutes.js
        ├── instantFoodRoutes.js
        └── notificationRoutes.js
```

## Exported functions (compatibility with existing app)

| Export | Purpose |
|--------|---------|
| `createRazorpayOrderV2` | Create Razorpay order (Mess / Instant Food) |
| `verifyRazorpayPaymentV2` | Verify payment + write mess subscription |
| `refundPayment` | Refund (future) |
| `acceptInstantOrder` | Homemaker accepts Instant Food order (transaction) |
| `startCooking`, `markReady` | Homemaker status updates |
| `markPickedUp`, `markDelivered` | Delivery partner status updates |
| `cancelInstantOrder` | User cancel (broadcasting only) |
| `processNotificationQueue` | Legacy notification_queue → FCM |
| `processInstantNotificationQueue` | instant_notification_queue → FCM |
| `cleanupOldNotificationsV2` | Scheduled cleanup |

## Setup

1. From this folder: `npm install`
2. Razorpay: `firebase functions:config:set razorpay.key_id="..." razorpay.key_secret="..."`
3. Deploy: From **Livein_User** root, either set `firebase.json` → `"functions": { "source": "ios/backend" }` to deploy this backend, or keep `"source": "functions"` for the Android backend. To deploy both, use multiple function targets or separate Firebase projects.

## Design

- **No business logic in index.js or route files** — only require + export.
- **Service layer:** Modules contain logic; routes call handlers and apply middleware.
- **Centralized errors:** `core/errorHandler.js` maps to `HttpsError`.
- **Transactions:** Accept order uses `transactionManager` for atomic update.
- **Validation:** `validationUtils`, `requireKeys`, `assertUserMatch` before DB writes.
- **Future:** Commission, analytics, refunds, delivery assignment scheduler can be added in modules without rewriting the stack.

## Seeding Instant Food menu

To seed 5 instant food items (with dummy images) so users see menu items in the app:

1. From this folder, ensure Firebase Admin credentials are available (e.g. set `GOOGLE_APPLICATION_CREDENTIALS` to your service account JSON for local run).
2. Run: `node scripts/seedInstantFoodMenu.js [societyId]`
   - If you omit `societyId`, the script uses `default_society` and prints a reminder. Ensure your test user’s `societyId` matches (or pass it: `node scripts/seedInstantFoodMenu.js your_society_id`).
3. The script downloads 5 images from the internet, uploads them to Firebase Storage at `instant_food_menu/{societyId}/{itemId}.jpg`, and writes 5 items to Realtime DB at `instant_food_menu/{societyId}/{itemId}`. The app reads that path and will show the items.
4. Storage read access must allow the app to load images (signed URLs are long-lived; if you use public bucket rules, images will work without signing).

## Testing

- Run `npm run lint` and `npm run format`.
- Use Firebase emulator: from project root, point `firebase.json` `functions.source` to `ios/backend` and run `firebase emulators:start --only functions`.
