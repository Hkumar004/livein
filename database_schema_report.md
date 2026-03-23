# Database Schema Report: Festival Collections & Expenses

This document outlines the strict Firebase Realtime Database schema for handling festival-related finances. The web developer should use this structure to securely read from and write to the Realtime database.

## 1. Festival Collections
**Node Path:** `festival_collections/{SOCIETY_ID_HERE}/{UNIQUE_FESTIVAL_ID}`

This node stores the collections gathered for a specific festival, including the top-level metadata and a list of individual flat-wise collections.

### Structure Breakdown:
- `{SOCIETY_ID_HERE}`: The unique ID identifying the society.
- `{UNIQUE_FESTIVAL_ID}`: A unique identifier for the festival event.

### Fields under `{UNIQUE_FESTIVAL_ID}`:
| Field Name | Type | Description |
| :--- | :--- | :--- |
| `festival name` | String | Name of the festival (e.g., "Diwali"). |
| `year` | String | The year of the festival (e.g., "2026"). |
| `total_collections` | Number | The overall total amount collected for this festival. |
| `collections` | Object | A sub-node containing all individual flat contributions. |

### Sub-node: `collections/{COLLECTION_PUSH_ID}`
Under the `collections` object, each entry is identified by a unique push ID.
| Field Name | Type | Description |
| :--- | :--- | :--- |
| `flat_no` | String | The flat number or contributor details (e.g., "A-101"). |
| `amount` | Number | The amount collected from this contributor. |
| [date](file:///c:/Users/Vanshika/AndroidStudioProjects/Livein_User/home/src/main/java/com/livein/tenant/home/ui/fragments/ExpensesFragment.kt#254-320) | String | Date of collection (Should ideally follow `dd-MM-yyyy` format). |

#### Example JSON:
```json
{
  "festival_collections": {
    "SOCIETY_ID_HERE": {
      "UNIQUE_FESTIVAL_ID_1": {
        "festival name": "Diwali",
        "year": "2026",
        "total_collections": 50000, 
        "collections": {
          "COLLECTION_PUSH_ID_1": {
            "flat_no": "A-101",
            "amount": 2000,
            "date": "10-10-2026"
          },
          "COLLECTION_PUSH_ID_2": {
            "flat_no": "B-205",
            "amount": 2000,
            "date": "11-10-2026"
          }
        }
      }
    }
  }
}
```

---

## 2. Festival Expenses
**Node Path:** `festival_expenses/{SOCIETY_ID_HERE}/{UNIQUE_FESTIVAL_ID}`

This node stores all individual expenses incurred during the specific festival.

### Structure Breakdown:
- `{SOCIETY_ID_HERE}`: The unique ID identifying the society.
- `{UNIQUE_FESTIVAL_ID}`: Must precisely match the festival ID used in `festival_collections`.

### Sub-node: `{EXPENSE_PUSH_ID}`
Under each `{UNIQUE_FESTIVAL_ID}`, expenses are stored with unique push IDs.
| Field Name | Type | Description |
| :--- | :--- | :--- |
| `title` | String | Short description of the expense (e.g., "Decoration"). |
| `amount` | Number | Cost of the expense. |
| [date](file:///c:/Users/Vanshika/AndroidStudioProjects/Livein_User/home/src/main/java/com/livein/tenant/home/ui/fragments/ExpensesFragment.kt#254-320) | String | Date the expense was made (Should ideally follow `dd-MM-yyyy` format). |
| `vendor` | String | The name of the vendor, business, or person paid. |

#### Example JSON:
```json
{
  "festival_expenses": {
    "SOCIETY_ID_HERE": {
      "UNIQUE_FESTIVAL_ID_1": {
        "EXPENSE_PUSH_ID_1": {
          "title": "Decoration",
          "amount": 15000,
          "date": "12-10-2026",
          "vendor": "Raj Decorators"
        },
        "EXPENSE_PUSH_ID_2": {
          "title": "Catering",
          "amount": 25000,
          "date": "15-10-2026",
          "vendor": "Sharma Caterers"
        }
      },
      "UNIQUE_FESTIVAL_ID_2": {
         // Expenses for Holi go here...
      }
    }
  }
}
```
