# Instant Food Menu — Admin Panel Task & Data Spec

This document is for the **web developer** building the **admin panel** section for **Live In Instant Food**. It describes only the **instant food menu products**: database path, data structure, storage format, and the exact task (list, add, edit, delete menu items).

---

## 1. Task Summary

In the **Admin Panel (Live In Admin)**:

- **Create a new section:** “Instant Food” (or “Live In Instant Food”).
- In that section, the admin must be able to:
  1. **Display a list** of all instant food menu products (menu items).
  2. **Add** a new menu item (product).
  3. **Edit** an existing menu item.
  4. **Delete** a menu item.

The list should show the menu items that users see in the **user app** (e.g. the list shown when users open Instant Food from the Mess page). The same data is used; the admin simply manages it.

---

## 2. Database Path (Firebase Realtime Database)

All instant food **menu items** are stored under:

```
instant_food_menu / {societyId} / {itemId}
```

- **Root path:** `instant_food_menu`
- **First level:** `societyId` (string). Each society (e.g. a housing society or “default_society”) has its own set of menu items.
- **Second level:** `itemId` (string). Unique key for each product (e.g. `dal_rice`, `pav_bhaji`). This is the **push key or custom ID** for the item.

**Examples:**

- `instant_food_menu/default_society/dal_rice` — one menu item for “default_society”.
- `instant_food_menu/default_society/pav_bhaji` — another item.
- `instant_food_menu/society_abc/item_123` — item for a different society.

The **user app** (e.g. iOS) reads from `instant_food_menu/{societyId}` for the user’s society and, if empty, falls back to `instant_food_menu/default_society`. The admin panel should allow managing items **per society** (or at least for a chosen society, e.g. `default_society` for a global menu).

---

## 3. Data Structure (Schema) for One Menu Item

Each **menu item** at `instant_food_menu/{societyId}/{itemId}` is a JSON object with the following fields. This is the **exact schema** the user app expects.

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `name` | string | **Yes** | Display name of the food item (e.g. "Dal Rice", "Pav Bhaji"). |
| `description` | string | No | Short description. Default: `""`. |
| `category` | string | No | Category for grouping (e.g. "Main", "Snacks", "Beverages"). Default: `"main"` or `""`. |
| `imageUrl` | string | No | Full URL of the product image. Can be a Firebase Storage URL or any public URL. Default: `""`. |
| `price` | number | **Yes** | Price in currency units (e.g. rupees). Stored as number (e.g. 80, 100). |
| `isAvailable` | boolean | No | Whether the item is available for order. Default: `true`. |
| `preparationTimeMinutes` | number | No | Estimated preparation time in minutes. Default: `0`. |
| `createdAt` | number | No | Timestamp when the item was created: **milliseconds since Unix epoch**. |
| `updatedAt` | number | No | Timestamp when the item was last updated: **milliseconds since Unix epoch**. |

**Notes:**

- The **key** of the item in the database is `itemId` (e.g. `dal_rice`). It can be a slug or a Firebase push key.
- **Timestamps:** Use `Date.now()` (JavaScript) or equivalent in your stack so that `createdAt` and `updatedAt` are in **milliseconds**.
- The user app only needs `name` to be present; other fields have defaults.

---

## 4. Example: One Item in the Database

Path: `instant_food_menu/default_society/dal_rice`

```json
{
  "name": "Dal Rice",
  "description": "Classic Indian dal with steamed rice",
  "category": "Main",
  "imageUrl": "https://firebasestorage.googleapis.com/...",
  "price": 80,
  "isAvailable": true,
  "preparationTimeMinutes": 15,
  "createdAt": 1739123456789,
  "updatedAt": 1739123456789
}
```

---

## 5. Storage Method (Summary)

- **Database:** Firebase **Realtime Database**.
- **Path:** `instant_food_menu/{societyId}/{itemId}`.
- **Format:** JSON object per item as in the table and example above.
- **Images:** Store the image in Firebase Storage (e.g. under a path like `instant_food_menu/{societyId}/{itemId}.jpg`) and put the resulting URL in `imageUrl`. Or use any public image URL.

No Cloud Functions are required for **reading or writing** the menu; the admin app can read/write these paths directly using the Firebase Realtime Database SDK (with appropriate security rules for admin-only access).

---

## 6. Admin Task Checklist

- [ ] Add a new section in the admin panel: **Instant Food** (or **Live In Instant Food**).
- [ ] **List:** Load and display all menu items from `instant_food_menu/{societyId}` (e.g. for a selected society or `default_society`). Show at least: name, category, price, isAvailable, and optionally image thumbnail.
- [ ] **Add:** Form to create a new item. Generate or choose `itemId`, set all fields (name, description, category, imageUrl, price, isAvailable, preparationTimeMinutes), set `createdAt` and `updatedAt` to current time (milliseconds), and write to `instant_food_menu/{societyId}/{itemId}`.
- [ ] **Edit:** Load existing item from `instant_food_menu/{societyId}/{itemId}`, show in form, update fields, set `updatedAt` to current time (milliseconds), and write back to the same path.
- [ ] **Delete:** Remove the node at `instant_food_menu/{societyId}/{itemId}` (and optionally the image in Storage if you use the same path convention).

---

## 7. Relation to User App (Reference Only)

- In the **user app** (e.g. iOS), the instant food menu is shown in a list that users reach via the **Mess** flow (e.g. “Instant Food” from the Mess page).
- The user app reads from the **same path**: `instant_food_menu/{societyId}` (with fallback to `default_society` if the society has no items).
- Any change you make in the admin panel (add/edit/delete) will **immediately** reflect in the user app, since both use the same Realtime Database path and schema above.

---

*This document describes only the **instant food menu items** (path, schema, and admin CRUD). It does not cover orders, payments, or other features.*
