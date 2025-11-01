# Shops Module - Day 1 Implementation

## Overview
This module implements the data foundation for the Shops feature in the Livein User project. It follows the existing project's architecture patterns and Firebase integration approach.

## Files Created

### Data Models
- `Shop.kt` - Represents a shop with owner, name, image, location, and approval status
- `Product.kt` - Represents a product belonging to a shop
- `CartItem.kt` - Helper class for order items
- `Order.kt` - Represents a customer order

### Repository Interface
- `ShopRepository.kt` - Contract for shop-related operations (Day 1 includes only admin and shop creation methods)

### Configuration Files
- `build.gradle.kts` - Module build configuration
- `AndroidManifest.xml` - Module manifest
- `consumer-rules.pro` - ProGuard rules for the module

### Security Rules
- `database.rules.json` - Firebase Realtime Database security rules for shops, products, and orders

## Architecture Notes

### Data Model Pattern
All data models follow the existing project pattern:
- Default values for all properties (required for Firebase deserialization)
- No-argument constructor (required for Firebase)
- No Parcelize (not used in the existing project)

### Repository Pattern
The repository interface follows the existing pattern:
- Uses `Resource<T>` wrapper for results
- Uses `Flow<Resource<T>>` for reactive data streams
- Uses `suspend` functions for async operations

### Firebase Security Rules
The security rules implement:
- Shop creation: Users can create shops with "pending" status
- Shop approval: Only admins (users with status "Approved" and role "admin") can approve/reject shops
- Product management: Only shop owners can manage their products
- Order management: Customers can create orders, shop owners can read their orders

## Next Steps (Future Days)
- Day 2-6: UI implementation, ViewModels, Fragments, and navigation
- Additional repository methods for product management and order processing
- Integration with existing navigation and theming systems
