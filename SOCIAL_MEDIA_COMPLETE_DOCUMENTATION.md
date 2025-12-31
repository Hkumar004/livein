# Social Media Platform - Complete Documentation

This document provides comprehensive documentation of the social media platform implementation, including all features, Firebase database structure, data models, API methods, and implementation details for iOS developers.

---

## Table of Contents

1. [Feature Overview](#1-feature-overview)
2. [Firebase Database Structure](#2-firebase-database-structure)
3. [Data Models](#3-data-models)
4. [Repository Methods (API Layer)](#4-repository-methods-api-layer)
5. [Post Creation Flow](#5-post-creation-flow)
6. [Notification System](#6-notification-system)
7. [UI Components and Navigation](#7-ui-components-and-navigation)
8. [Media Handling](#8-media-handling)
9. [Real-time Features](#9-real-time-features)
10. [Error Handling and Edge Cases](#10-error-handling-and-edge-cases)
11. [Security Rules (Firebase)](#11-security-rules-firebase)
12. [iOS Implementation Notes](#12-ios-implementation-notes)

---

## 1. Feature Overview

### 1.1 Implemented Features

#### ✅ Post Creation
- **Status**: Fully functional
- **Features**:
  - Text posts with captions (max 500 characters)
  - Multiple image uploads (with compression)
  - Video uploads (with compression and thumbnail generation)
  - Hashtag extraction from captions (auto-detects `#hashtag` patterns)
  - Media preview before posting
  - Background upload with progress tracking
  - Character counter for captions
  - Hashtag highlighting in UI

#### ✅ Social Feed Display
- **Status**: Fully functional
- **Features**:
  - Feed display with posts from user's society
  - Pagination (infinite scroll, 10 posts per page)
  - Pull-to-refresh
  - Empty state handling
  - Error state handling
  - Media carousel for images (ViewPager2 with page indicators)
  - Video playback with ExoPlayer
  - Full-width video display
  - Square image display (Instagram-like)

#### ✅ Like Functionality
- **Status**: Fully functional
- **Features**:
  - Like/unlike posts
  - Real-time like count updates
  - Like state tracking (check if user liked a post)
  - Optimistic UI updates
  - Heart icon (filled/outline) visual feedback

#### ✅ Comments System
- **Status**: Fully functional
- **Features**:
  - Add comments to posts (max 500 characters)
  - Display comments with pagination (20 comments per page)
  - Real-time comment updates
  - Real-time comment count updates
  - Character counter for comments
  - User profile photos in comments
  - Timestamp display

#### ✅ Post Detail View
- **Status**: Fully functional
- **Features**:
  - Full post display with all media
  - Like functionality
  - Comment count display
  - Share functionality
  - Navigation from feed to detail
  - Deep linking support

#### ✅ Notifications
- **Status**: Fully functional
- **Features**:
  - FCM notifications for new posts
  - Notifications sent to all society members
  - Expanded notification layout with post preview
  - Deep linking to post detail on notification click
  - Custom notification data payload

#### ✅ Media Handling
- **Status**: Fully functional
- **Features**:
  - Image compression (max 200KB, quality 40-90)
  - Video compression (720p max, 2Mbps bitrate, H.264 codec)
  - Video thumbnail generation
  - Multiple media per post
  - Background upload with progress tracking
  - Global upload progress bar in MainActivity

### 1.2 User Flows

#### Creating a Post
1. User navigates to Create Post screen
2. User enters caption (optional, max 500 chars)
3. User selects media (images/videos) - optional
4. User sees media preview with remove option
5. User clicks "Post" button
6. App immediately navigates to feed
7. Upload continues in background
8. Global progress bar shows upload status
9. Post appears in feed when upload completes
10. Notifications sent to all society members

#### Viewing Feed
1. User opens Social Feed
2. Posts load with pagination (10 per page)
3. User can pull to refresh
4. User can scroll to load more
5. User can like posts (heart icon)
6. User can tap comment icon to open comments
7. User can tap post to view detail
8. User can share posts

#### Interacting with Posts
1. **Like**: Tap heart icon → Optimistic update → Firestore update → Real-time count update
2. **Comment**: Tap comment icon → Bottom sheet opens → Enter comment → Send → Real-time update
3. **View Detail**: Tap post → Navigate to PostDetailFragment → Full post view
4. **Share**: Tap share icon → Share dialog → Copy link or share via system share

---

## 2. Firebase Database Structure

### 2.1 Firestore Collections

#### `posts` Collection

**Path**: `posts/{postId}`

**Document Structure**:
```json
{
  "postId": "string (document ID)",
  "societyId": "string",
  "authorId": "string",
  "author": {
    "name": "string",
    "profilePhoto": "string (URL)"
  },
  "type": "string (text|image|video)",
  "caption": "string (max 500 chars)",
  "media": [
    {
      "url": "string (Storage URL)",
      "type": "string (image|video)",
      "thumbnailUrl": "string (Storage URL, for videos)",
      "width": "number",
      "height": "number"
    }
  ],
  "likeCount": "number (default: 0)",
  "commentCount": "number (default: 0)",
  "hashtags": ["string"],
  "createdAt": "Timestamp"
}
```

**Subcollections**:

##### `posts/{postId}/likes/{userId}`
- **Document ID**: User ID who liked the post
- **Document Structure**:
```json
{
  "userId": "string",
  "likedAt": "Timestamp"
}
```

##### `posts/{postId}/comments/{commentId}`
- **Document ID**: Auto-generated comment ID
- **Document Structure**:
```json
{
  "commentId": "string (document ID)",
  "userId": "string",
  "userName": "string",
  "userProfilePhoto": "string (URL)",
  "text": "string (max 500 chars)",
  "createdAt": "Timestamp"
}
```

**Indexes Required**:
- Composite index: `societyId` (ascending) + `createdAt` (descending)
- This index is required for the feed query: `whereEqualTo("societyId", ...).orderBy("createdAt", DESCENDING)`

**Query Patterns**:
- **Feed Query**: `posts.whereEqualTo("societyId", societyId).orderBy("createdAt", DESCENDING).limit(10)`
- **Pagination**: Use `startAfter(lastVisibleDoc)` for subsequent pages
- **Single Post**: `posts.document(postId).get()`

### 2.2 Firebase Storage Structure

**Base Path**: `posts/{societyId}/{postId}/`

**File Naming Convention**:
- **Images**: `media_{index}.jpg` (e.g., `media_0.jpg`, `media_1.jpg`)
- **Videos**: `video_{index}.mp4` (e.g., `video_0.mp4`)
- **Video Thumbnails**: `thumb_{index}.jpg` (e.g., `thumb_0.jpg`)

**Example Structure**:
```
posts/
  └── {societyId}/
      └── {postId}/
          ├── media_0.jpg
          ├── media_1.jpg
          ├── video_0.mp4
          └── thumb_0.jpg
```

**Storage Rules** (Recommended):
```javascript
rules_version = '2';
service firebase.storage {
  match /b/{bucket}/o {
    match /posts/{societyId}/{postId}/{allPaths=**} {
      // Allow read for authenticated users in the same society
      allow read: if request.auth != null && 
                     resource.metadata.societyId == request.auth.token.societyId;
      
      // Allow write for authenticated users in the same society
      allow write: if request.auth != null && 
                      request.resource.metadata.societyId == request.auth.token.societyId;
    }
  }
}
```

**Access Patterns**:
- **Upload**: `storage.reference.child("posts/{societyId}/{postId}/media_{index}.jpg").putFile(uri)`
- **Download**: `storage.reference.child("posts/{societyId}/{postId}/media_{index}.jpg").downloadUrl`

### 2.3 Firebase Realtime Database Structure

#### `users/{userId}/societyId`
- **Type**: String
- **Purpose**: Stores user's society membership
- **Access**: Read by authenticated users

#### `user_tokens/{societyId}/{userId}`
- **Type**: String (FCM token)
- **Purpose**: Stores FCM tokens for notification delivery
- **Structure**:
```
user_tokens/
  └── {societyId}/
      └── {userId}: "FCM_TOKEN_STRING"
```

#### `notification_queue/{notificationId}`
- **Type**: Object
- **Purpose**: Queue for Cloud Functions to process FCM notifications
- **Document Structure**:
```json
{
  "type": "string (new_post|new_order|order_completed|order_cancelled)",
  "recipientUserId": "string (optional, for individual notifications)",
  "recipientSocietyId": "string (for society-wide notifications)",
  "topic": "string (optional, for topic-based notifications, format: society_{societyId})",
  "title": "string",
  "body": "string",
  "data": {
    "postId": "string (for new_post type)",
    "societyId": "string",
    "authorName": "string",
    "postPreview": "string (first 100 chars of caption)",
    "hasMedia": "boolean",
    "type": "string",
    "screen": "string (post_detail|order_detail)",
    "orderId": "string (for order types)",
    "shopId": "string (for order types)"
  },
  "fcmToken": "string (optional, for direct sending)",
  "timestamp": "number (milliseconds since epoch)"
}
```

**Notification Flow**:
1. App creates notification entry in `notification_queue`
2. Cloud Function listens to `notification_queue` changes
3. Cloud Function sends FCM message using token from `user_tokens` or topic
4. App receives FCM message in `NotificationService`
5. App displays notification and handles deep linking

---

## 3. Data Models

### 3.1 SocialPost

**File**: `home/src/main/java/com/livein/tenant/home/data/model/SocialPost.kt`

**Kotlin Definition**:
```kotlin
data class SocialPost(
    val postId: String = "",
    val societyId: String = "",
    val authorId: String = "",
    val author: Author = Author(),
    val type: String = "text",
    val caption: String = "",
    val media: List<MediaItem> = emptyList(),
    val likeCount: Int = 0,
    val commentCount: Int = 0,
    val hashtags: List<String> = emptyList(),
    val createdAt: Timestamp? = null
)
```

**Field Descriptions**:
- `postId`: Unique identifier for the post (Firestore document ID)
- `societyId`: ID of the society this post belongs to
- `authorId`: User ID of the post author
- `author`: Author information object (name, profilePhoto)
- `type`: Post type - "text", "image", or "video"
- `caption`: Post caption text (max 500 characters)
- `media`: List of media items (images/videos) attached to the post
- `likeCount`: Total number of likes (updated in real-time)
- `commentCount`: Total number of comments (updated in real-time)
- `hashtags`: List of hashtags extracted from caption (lowercase, without #)
- `createdAt`: Firestore Timestamp of when post was created

**JSON Example**:
```json
{
  "postId": "abc123",
  "societyId": "society_xyz",
  "authorId": "user_123",
  "author": {
    "name": "John Doe",
    "profilePhoto": "https://storage.googleapis.com/..."
  },
  "type": "image",
  "caption": "Beautiful sunset! #sunset #nature",
  "media": [
    {
      "url": "https://storage.googleapis.com/.../media_0.jpg",
      "type": "image",
      "thumbnailUrl": "",
      "width": 1280,
      "height": 720
    }
  ],
  "likeCount": 5,
  "commentCount": 2,
  "hashtags": ["sunset", "nature"],
  "createdAt": {
    "seconds": 1704067200,
    "nanoseconds": 0
  }
}
```

### 3.2 Author

**File**: `home/src/main/java/com/livein/tenant/home/data/model/SocialPost.kt`

**Kotlin Definition**:
```kotlin
data class Author(
    val name: String = "",
    val profilePhoto: String = ""
)
```

**Field Descriptions**:
- `name`: Display name of the author
- `profilePhoto`: URL to author's profile photo (empty string if no photo)

**JSON Example**:
```json
{
  "name": "John Doe",
  "profilePhoto": "https://storage.googleapis.com/.../profile.jpg"
}
```

### 3.3 MediaItem

**File**: `home/src/main/java/com/livein/tenant/home/data/model/SocialPost.kt`

**Kotlin Definition**:
```kotlin
data class MediaItem(
    val url: String = "",
    val type: String = "",
    val thumbnailUrl: String = "",
    val width: Int = 0,
    val height: Int = 0
)
```

**Field Descriptions**:
- `url`: Firebase Storage URL of the media file
- `type`: Media type - "image" or "video"
- `thumbnailUrl`: URL to video thumbnail (empty for images)
- `width`: Width in pixels (0 if not set)
- `height`: Height in pixels (0 if not set)

**JSON Example**:
```json
{
  "url": "https://storage.googleapis.com/.../video_0.mp4",
  "type": "video",
  "thumbnailUrl": "https://storage.googleapis.com/.../thumb_0.jpg",
  "width": 1280,
  "height": 720
}
```

### 3.4 Like

**File**: `home/src/main/java/com/livein/tenant/home/data/model/Like.kt`

**Kotlin Definition**:
```kotlin
data class Like(
    val userId: String = "",
    val likedAt: Timestamp? = null
)
```

**Field Descriptions**:
- `userId`: User ID who liked the post
- `likedAt`: Firestore Timestamp of when the like was created

**JSON Example**:
```json
{
  "userId": "user_456",
  "likedAt": {
    "seconds": 1704067300,
    "nanoseconds": 0
  }
}
```

### 3.5 SocialComment

**File**: `home/src/main/java/com/livein/tenant/home/data/model/Comment.kt`

**Kotlin Definition**:
```kotlin
data class SocialComment(
    val commentId: String = "",
    val userId: String = "",
    val userName: String = "",
    val userProfilePhoto: String = "",
    val text: String = "",
    val createdAt: Timestamp? = null
)
```

**Field Descriptions**:
- `commentId`: Unique identifier for the comment (Firestore document ID)
- `userId`: User ID of the comment author
- `userName`: Display name of the comment author
- `userProfilePhoto`: URL to comment author's profile photo
- `text`: Comment text (max 500 characters)
- `createdAt`: Firestore Timestamp of when comment was created

**JSON Example**:
```json
{
  "commentId": "comment_789",
  "userId": "user_123",
  "userName": "Jane Smith",
  "userProfilePhoto": "https://storage.googleapis.com/.../profile.jpg",
  "text": "Great post!",
  "createdAt": {
    "seconds": 1704067400,
    "nanoseconds": 0
  }
}
```

### 3.6 LocalMedia

**File**: `home/src/main/java/com/livein/tenant/home/data/model/LocalMedia.kt`

**Kotlin Definition**:
```kotlin
data class LocalMedia(
    val uri: Uri,
    val type: MediaType
)

enum class MediaType {
    IMAGE, VIDEO
}
```

**Field Descriptions**:
- `uri`: Android URI of the local media file
- `type`: Media type enum - `IMAGE` or `VIDEO`

**Usage**: Used for local media selection before upload. Not stored in Firebase.

### 3.7 UploadState

**File**: `home/src/main/java/com/livein/tenant/home/data/UploadStateManager.kt`

**Kotlin Definition**:
```kotlin
enum class UploadStatus {
    IDLE,
    COMPRESSING,
    UPLOADING,
    COMPLETE,
    ERROR
}

data class UploadState(
    val status: UploadStatus = UploadStatus.IDLE,
    val progress: Int = 0, // 0-100
    val currentOperation: String = "",
    val errorMessage: String? = null
)
```

**Field Descriptions**:
- `status`: Current upload status enum
- `progress`: Upload progress percentage (0-100)
- `currentOperation`: Human-readable description of current operation
- `errorMessage`: Error message if status is ERROR

**Usage**: Tracks background upload state for global progress bar in MainActivity.

---

## 4. Repository Methods (API Layer)

### 4.1 Post Fetching

#### `fetchInitialPosts`

**Signature**:
```kotlin
fun fetchInitialPosts(
    societyId: String,
    onSuccess: (List<SocialPost>, DocumentSnapshot?) -> Unit,
    onError: (Exception) -> Unit
)
```

**Description**: Fetches the first page of posts for a society (10 posts).

**Parameters**:
- `societyId`: Society ID to fetch posts from
- `onSuccess`: Callback with posts list and last visible document for pagination
- `onError`: Error callback

**Firestore Query**:
```kotlin
firestore.collection("posts")
    .whereEqualTo("societyId", societyId)
    .orderBy("createdAt", Query.Direction.DESCENDING)
    .limit(10)
```

**Usage Example**:
```kotlin
repository.fetchInitialPosts(
    societyId = "society_xyz",
    onSuccess = { posts, lastDoc ->
        // Update UI with posts
        // Store lastDoc for pagination
    },
    onError = { exception ->
        // Handle error
    }
)
```

#### `fetchMorePosts`

**Signature**:
```kotlin
fun fetchMorePosts(
    societyId: String,
    lastVisibleDoc: DocumentSnapshot,
    onSuccess: (List<SocialPost>, DocumentSnapshot?) -> Unit,
    onError: (Exception) -> Unit
)
```

**Description**: Fetches the next page of posts using pagination.

**Parameters**:
- `societyId`: Society ID to fetch posts from
- `lastVisibleDoc`: Last document from previous page (for `startAfter`)
- `onSuccess`: Callback with posts list and new last visible document
- `onError`: Error callback

**Firestore Query**:
```kotlin
firestore.collection("posts")
    .whereEqualTo("societyId", societyId)
    .orderBy("createdAt", Query.Direction.DESCENDING)
    .startAfter(lastVisibleDoc)
    .limit(10)
```

#### `getPostById`

**Signature**:
```kotlin
fun getPostById(
    postId: String,
    onSuccess: (SocialPost?) -> Unit,
    onError: (Exception) -> Unit
)
```

**Description**: Fetches a single post by ID (for post detail view).

**Parameters**:
- `postId`: Post ID to fetch
- `onSuccess`: Callback with post (null if not found)
- `onError`: Error callback

**Firestore Query**:
```kotlin
firestore.collection("posts").document(postId).get()
```

### 4.2 Like Operations

#### `toggleLike`

**Signature**:
```kotlin
fun toggleLike(
    postId: String,
    userId: String,
    isCurrentlyLiked: Boolean,
    onSuccess: (Boolean) -> Unit,
    onError: (Exception) -> Unit
)
```

**Description**: Toggles like state for a post. If currently liked, removes like. If not liked, adds like.

**Parameters**:
- `postId`: Post ID to like/unlike
- `userId`: User ID performing the action
- `isCurrentlyLiked`: Current like state (for optimistic update)
- `onSuccess`: Callback with new like state (true = liked, false = unliked)
- `onError`: Error callback

**Firestore Operations**:
- **Like**: Create document in `posts/{postId}/likes/{userId}`, increment `likeCount`
- **Unlike**: Delete document from `posts/{postId}/likes/{userId}`, decrement `likeCount`

**Usage Example**:
```kotlin
repository.toggleLike(
    postId = "post_123",
    userId = "user_456",
    isCurrentlyLiked = false,
    onSuccess = { isLiked ->
        // Update UI: show filled heart if isLiked, outline if !isLiked
    },
    onError = { exception ->
        // Handle error, revert optimistic update
    }
)
```

#### `checkIfLiked`

**Signature**:
```kotlin
fun checkIfLiked(
    postId: String,
    userId: String,
    onSuccess: (Boolean) -> Unit,
    onError: (Exception) -> Unit
)
```

**Description**: Checks if a user has liked a specific post.

**Parameters**:
- `postId`: Post ID to check
- `userId`: User ID to check
- `onSuccess`: Callback with boolean (true if liked)
- `onError`: Error callback

**Firestore Query**:
```kotlin
firestore.collection("posts")
    .document(postId)
    .collection("likes")
    .document(userId)
    .get()
```

#### `getLikes`

**Signature**:
```kotlin
fun getLikes(
    postId: String,
    onSuccess: (List<Like>) -> Unit,
    onError: (Exception) -> Unit
)
```

**Description**: Gets all likes for a post (for post detail view).

**Parameters**:
- `postId`: Post ID to get likes for
- `onSuccess`: Callback with list of likes
- `onError`: Error callback

**Firestore Query**:
```kotlin
firestore.collection("posts")
    .document(postId)
    .collection("likes")
    .orderBy("likedAt", Query.Direction.DESCENDING)
    .get()
```

#### `listenToLikeCount`

**Signature**:
```kotlin
fun listenToLikeCount(
    postId: String,
    onUpdate: (Int) -> Unit
): ListenerRegistration
```

**Description**: Sets up a real-time listener for like count changes.

**Parameters**:
- `postId`: Post ID to listen to
- `onUpdate`: Callback called whenever like count changes

**Returns**: `ListenerRegistration` - must be removed in `onDestroy`/`onDestroyView`

**Firestore Listener**:
```kotlin
firestore.collection("posts")
    .document(postId)
    .addSnapshotListener { snapshot, error ->
        val likeCount = snapshot?.getLong("likeCount")?.toInt() ?: 0
        onUpdate(likeCount)
    }
```

**Usage Example**:
```kotlin
val listener = repository.listenToLikeCount(postId) { count ->
    // Update UI with new count
}

// Clean up
override fun onDestroyView() {
    listener.remove()
}
```

### 4.3 Comment Operations

#### `addComment`

**Signature**:
```kotlin
fun addComment(
    postId: String,
    comment: SocialComment,
    onSuccess: (String) -> Unit,
    onError: (Exception) -> Unit
)
```

**Description**: Adds a comment to a post.

**Parameters**:
- `postId`: Post ID to add comment to
- `comment`: Comment object (commentId will be auto-generated)
- `onSuccess`: Callback with generated comment ID
- `onError`: Error callback

**Firestore Operations**:
- Create document in `posts/{postId}/comments/{commentId}`
- Increment `commentCount` on post document

**Usage Example**:
```kotlin
val comment = SocialComment(
    userId = currentUserId,
    userName = currentUserName,
    userProfilePhoto = currentUserPhoto,
    text = "Great post!",
    createdAt = Timestamp.now()
)

repository.addComment(
    postId = "post_123",
    comment = comment,
    onSuccess = { commentId ->
        // Comment added successfully
    },
    onError = { exception ->
        // Handle error
    }
)
```

#### `getComments`

**Signature**:
```kotlin
fun getComments(
    postId: String,
    lastVisibleDoc: DocumentSnapshot? = null,
    onSuccess: (List<SocialComment>, DocumentSnapshot?) -> Unit,
    onError: (Exception) -> Unit
)
```

**Description**: Gets comments for a post with pagination (20 comments per page).

**Parameters**:
- `postId`: Post ID to get comments for
- `lastVisibleDoc`: Last document from previous page (null for first page)
- `onSuccess`: Callback with comments list and last visible document
- `onError`: Error callback

**Firestore Query**:
```kotlin
firestore.collection("posts")
    .document(postId)
    .collection("comments")
    .orderBy("createdAt", Query.Direction.DESCENDING)
    .limit(20)
    .startAfter(lastVisibleDoc) // if lastVisibleDoc != null
```

#### `listenToComments`

**Signature**:
```kotlin
fun listenToComments(
    postId: String,
    onUpdate: (List<SocialComment>) -> Unit
): ListenerRegistration
```

**Description**: Sets up a real-time listener for comment list changes.

**Parameters**:
- `postId`: Post ID to listen to
- `onUpdate`: Callback called whenever comments change

**Returns**: `ListenerRegistration` - must be removed in `onDestroy`/`onDestroyView`

**Firestore Listener**:
```kotlin
firestore.collection("posts")
    .document(postId)
    .collection("comments")
    .orderBy("createdAt", Query.Direction.DESCENDING)
    .limit(50)
    .addSnapshotListener { snapshot, error ->
        val comments = snapshot?.documents?.mapNotNull { doc ->
            doc.toObject(SocialComment::class.java)?.copy(commentId = doc.id)
        } ?: emptyList()
        onUpdate(comments)
    }
```

#### `listenToCommentCount`

**Signature**:
```kotlin
fun listenToCommentCount(
    postId: String,
    onUpdate: (Int) -> Unit
): ListenerRegistration
```

**Description**: Sets up a real-time listener for comment count changes.

**Parameters**:
- `postId`: Post ID to listen to
- `onUpdate`: Callback called whenever comment count changes

**Returns**: `ListenerRegistration` - must be removed in `onDestroy`/`onDestroyView`

---

## 5. Post Creation Flow

### 5.1 Overview

The post creation flow handles media compression, upload, Firestore document creation, and notification triggering. All operations run in the background using coroutines.

### 5.2 Step-by-Step Flow

1. **User Input**:
   - User enters caption (optional, max 500 chars)
   - User selects media (images/videos) - optional
   - User clicks "Post" button

2. **Immediate Navigation**:
   - App navigates to Social Feed immediately
   - Upload continues in background
   - Global progress bar appears in MainActivity

3. **Hashtag Extraction**:
   - Extract hashtags from caption using regex: `#(\w+)`
   - Convert to lowercase
   - Remove duplicates

4. **Media Processing** (if media exists):
   - For each media item:
     - **Images**:
       - Compress image (max 200KB, quality 40-90)
       - Upload to Storage: `posts/{societyId}/{postId}/media_{index}.jpg`
       - Get download URL
     - **Videos**:
       - Compress video (720p max, 2Mbps, H.264)
       - Generate thumbnail
       - Upload video: `posts/{societyId}/{postId}/video_{index}.mp4`
       - Upload thumbnail: `posts/{societyId}/{postId}/thumb_{index}.jpg`
       - Get download URLs

5. **Progress Tracking**:
   - Compression: 30% of total progress
   - Upload: 70% of total progress
   - Real-time progress updates via `UploadStateManager`

6. **Firestore Document Creation**:
   - Create document in `posts` collection
   - Set all fields (postId, societyId, authorId, author, type, caption, media, hashtags, likeCount=0, commentCount=0, createdAt)

7. **Notification Triggering**:
   - Call `PostNotificationHelper.notifySocietyMembersNewPost()`
   - Creates notification entries in Realtime Database `notification_queue`
   - Cloud Functions process queue and send FCM messages

8. **Completion**:
   - `UploadStateManager.completeUpload()` called
   - Progress bar shows "Upload complete!"
   - Post appears in feed (if real-time listener is active)

### 5.3 Code Flow

**ViewModel** (`CreatePostViewModel.kt`):
```kotlin
fun createPost(caption: String, authorName: String) {
    viewModelScope.launch {
        UploadStateManager.startUpload()
        val uploadedMedia = uploadMediaSequentially(...)
        savePost(...)
    }
}
```

**Media Upload**:
```kotlin
private suspend fun uploadMediaSequentially(...): List<MediaItem> {
    for ((index, media) in mediaList.withIndex()) {
        if (media.type == MediaType.IMAGE) {
            // Compress
            val compressedUri = ImageCompressor.compress(context, media.uri)
            // Upload
            val ref = storage.reference.child("posts/$societyId/$postId/media_$index.jpg")
            ref.putFile(compressedUri).await()
            val downloadUrl = ref.downloadUrl.await()
            uploaded.add(MediaItem(downloadUrl.toString(), "image"))
        } else {
            // Video compression and upload
        }
    }
    return uploaded
}
```

**Save Post**:
```kotlin
private suspend fun savePost(...) {
    val post = SocialPost(...)
    postRef.set(post).await()
    PostNotificationHelper.notifySocietyMembersNewPost(...)
    UploadStateManager.completeUpload()
}
```

---

## 6. Notification System

### 6.1 Overview

The notification system sends FCM notifications to all society members when a new post is created. It uses Firebase Realtime Database queue and Cloud Functions for delivery.

### 6.2 Notification Flow

1. **Post Created**:
   - `PostNotificationHelper.notifySocietyMembersNewPost()` called
   - Fetches all user IDs in the society from Realtime Database

2. **Queue Creation**:
   - Creates notification entry in `notification_queue/{notificationId}`
   - Entry contains: type, recipientUserId, recipientSocietyId, title, body, data, timestamp

3. **Cloud Function Processing**:
   - Cloud Function listens to `notification_queue` changes
   - Fetches FCM token from `user_tokens/{societyId}/{userId}`
   - Sends FCM message using Firebase Admin SDK

4. **FCM Delivery**:
   - FCM delivers message to device
   - `NotificationService.onMessageReceived()` called

5. **Notification Display**:
   - App displays notification with expanded layout (BigTextStyle)
   - Notification includes post preview (first 100 chars)

6. **Deep Linking**:
   - User taps notification
   - `MainActivity` receives intent with `notification_postId` extra
   - App navigates to `PostDetailFragment` with postId

### 6.3 Notification Data Structure

**Queue Entry** (`notification_queue/{notificationId}`):
```json
{
  "type": "new_post",
  "recipientUserId": "user_123",
  "recipientSocietyId": "society_xyz",
  "title": "John Doe shared a new post",
  "body": "Beautiful sunset! #sunset #nature...",
  "data": {
    "postId": "post_abc",
    "societyId": "society_xyz",
    "authorName": "John Doe",
    "postPreview": "Beautiful sunset! #sunset #nature",
    "hasMedia": true,
    "type": "new_post",
    "screen": "post_detail"
  },
  "timestamp": 1704067200000
}
```

**FCM Message** (sent by Cloud Function):
```json
{
  "token": "FCM_TOKEN_STRING",
  "notification": {
    "title": "John Doe shared a new post",
    "body": "Beautiful sunset! #sunset #nature..."
  },
  "data": {
    "type": "new_post",
    "postId": "post_abc",
    "societyId": "society_xyz",
    "authorName": "John Doe",
    "postPreview": "Beautiful sunset! #sunset #nature",
    "hasMedia": "true",
    "screen": "post_detail"
  }
}
```

### 6.4 NotificationService Implementation

**File**: `app/src/main/java/com/livein/tenant/NotificationService.kt`

**Key Methods**:

```kotlin
override fun onMessageReceived(remoteMessage: RemoteMessage) {
    val notificationType = remoteMessage.data["type"]
    val postId = remoteMessage.data["postId"]
    
    if (notificationType == "new_post" && postId != null) {
        showPostNotification(
            title = remoteMessage.data["title"] ?: "New Post",
            postPreview = remoteMessage.data["postPreview"] ?: "",
            postId = postId,
            authorName = remoteMessage.data["authorName"] ?: "Someone"
        )
    }
}

private fun showPostNotification(
    title: String,
    postPreview: String,
    postId: String,
    authorName: String
) {
    val intent = Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        putExtra("notification_type", "new_post")
        putExtra("notification_postId", postId)
    }
    
    val bigTextStyle = NotificationCompat.BigTextStyle()
        .bigText(postPreview)
        .setSummaryText("New Post")
    
    val notification = NotificationCompat.Builder(this, "announcements_channel")
        .setSmallIcon(R.drawable.ic_notifications)
        .setContentTitle(title)
        .setContentText(postPreview.take(100) + if (postPreview.length > 100) "..." else "")
        .setStyle(bigTextStyle)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setContentIntent(pendingIntent)
        .setAutoCancel(true)
        .build()
    
    notificationManager.notify(notificationId, notification)
}
```

### 6.5 Deep Link Handling

**MainActivity** (`app/src/main/java/com/livein/tenant/ui/main/MainActivity.kt`):

```kotlin
private fun handleNotificationNavigation() {
    val postId = intent.getStringExtra("notification_postId")
    val notificationType = intent.getStringExtra("notification_type")
    
    if (notificationType == "new_post" && postId != null) {
        // Navigate to PostDetailFragment
        navController.navigate(
            Destination.PostDetailFragment(postId = postId)
        )
    }
}
```

---

## 7. UI Components and Navigation

### 7.1 Fragments

#### SocialFeedFragment

**File**: `home/src/main/java/com/livein/tenant/home/ui/social/SocialFeedFragment.kt`

**Purpose**: Main feed display showing all posts from user's society.

**Features**:
- RecyclerView with pagination
- SwipeRefreshLayout for pull-to-refresh
- Empty state view
- Error state view
- Loading skeleton
- FloatingActionButton to create post

**Navigation**:
- Tap post → Navigate to `PostDetailFragment`
- Tap FAB → Navigate to `CreatePostFragment`
- Tap like icon → Toggle like
- Tap comment icon → Open `CommentsBottomSheet`
- Tap share icon → Open share dialog

#### CreatePostFragment

**File**: `home/src/main/java/com/livein/tenant/home/ui/social/CreatePostFragment.kt`

**Purpose**: Post creation screen.

**Features**:
- TextInputLayout for caption (max 500 chars)
- Character counter
- Hashtag highlighting
- Media preview RecyclerView
- Remove media button
- "Add Media" button
- "Post" button

**Navigation**:
- After posting → Navigate to `SocialFeedFragment`
- Upload continues in background

#### PostDetailFragment

**File**: `home/src/main/java/com/livein/tenant/home/ui/social/PostDetailFragment.kt`

**Purpose**: Single post detail view.

**Features**:
- Full post display
- Media carousel (ViewPager2)
- Like button with count
- Comment button with count
- Share button
- Comments bottom sheet

**Navigation**:
- Tap comment icon → Open `CommentsBottomSheet`
- Tap share icon → Open share dialog
- Back → Navigate back to feed

#### CommentsBottomSheet

**File**: `home/src/main/java/com/livein/tenant/home/ui/social/CommentsBottomSheet.kt`

**Purpose**: Comments display and input.

**Features**:
- RecyclerView for comments list
- Pagination (load more button)
- Real-time comment updates
- Comment input with character counter
- Send button (MaterialButton with orange theme)

**Navigation**:
- Dismiss → Close bottom sheet

### 7.2 Navigation Flow

```
SocialFeedFragment
    ├── Tap Post → PostDetailFragment
    │       ├── Tap Comment → CommentsBottomSheet
    │       └── Tap Share → ShareDialog
    │
    ├── Tap FAB → CreatePostFragment
    │       └── Post → SocialFeedFragment (upload continues)
    │
    ├── Tap Like → Toggle Like (optimistic update)
    ├── Tap Comment → CommentsBottomSheet
    └── Tap Share → ShareDialog
```

### 7.3 Deep Linking

**Deep Link Format**: `livein://post/{societyId}/{postId}`

**AndroidManifest Configuration**:
```xml
<intent-filter android:autoVerify="true">
    <action android:name="android.intent.action.VIEW" />
    <category android:name="android.intent.category.DEFAULT" />
    <category android:name="android.intent.category.BROWSABLE" />
    <data
        android:scheme="livein"
        android:host="post" />
</intent-filter>
```

**MainActivity Handling**:
```kotlin
override fun onNewIntent(intent: Intent?) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleDeepLink(intent)
}

private fun handleDeepLink(intent: Intent?) {
    val uri = intent?.data ?: return
    if (uri.scheme == "livein" && uri.host == "post") {
        val pathSegments = uri.pathSegments
        if (pathSegments.size >= 2) {
            val societyId = pathSegments[0]
            val postId = pathSegments[1]
            navController.navigate(Destination.PostDetailFragment(postId = postId))
        }
    }
}
```

---

## 8. Media Handling

### 8.1 Image Compression

**File**: `core/src/main/java/com/livein/tenant/core/utils/ImageCompressor.kt`

**Algorithm**:
1. Load image with `BitmapFactory` (decode bounds first)
2. Calculate `inSampleSize` to scale down to max 1280x1280
3. Decode scaled bitmap
4. Compress with JPEG format, starting at quality 90
5. Reduce quality by 5 until file size < 200KB or quality < 40

**Parameters**:
- **Max Size**: 200KB
- **Max Dimensions**: 1280x1280 pixels
- **Quality Range**: 40-90
- **Format**: JPEG

**Usage**:
```kotlin
val compressedUri = ImageCompressor.compress(context, originalUri)
```

### 8.2 Video Compression

**File**: `core/src/main/java/com/livein/tenant/core/utils/VideoCompressor.kt`

**Algorithm**:
1. Extract video track using `MediaExtractor`
2. Decode video using `MediaCodec` decoder
3. Encode video using `MediaCodec` encoder with:
   - **Codec**: H.264 (AVC)
   - **Max Resolution**: 1280x720 (720p)
   - **Bitrate**: 2 Mbps
   - **Frame Rate**: 30 fps
   - **I-Frame Interval**: 2 seconds
4. Mux video using `MediaMuxer` to MP4 format

**Parameters**:
- **Max Resolution**: 1280x720 (maintains aspect ratio)
- **Bitrate**: 2,000,000 bps (2 Mbps)
- **Frame Rate**: 30 fps
- **Format**: MP4 (H.264)

**Usage**:
```kotlin
val compressedUri = VideoCompressor.compress(context, originalUri)
```

### 8.3 Video Thumbnail Generation

**File**: `core/src/main/java/com/livein/tenant/core/utils/VideoThumbnailGenerator.kt`

**Algorithm**:
1. Extract frame at 1 second mark using `MediaMetadataRetriever`
2. Scale thumbnail to reasonable size
3. Compress as JPEG

**Usage**:
```kotlin
val thumbnailFile = VideoThumbnailGenerator.generate(context, videoUri)
```

### 8.4 Media Display

#### Images

**Component**: `ViewPager2` with `MediaViewPagerAdapter`

**Layout**: `item_media_fullscreen.xml`

**Features**:
- Swipeable image carousel
- Page indicators (dots)
- Square aspect ratio (1:1) for feed
- Full-width for detail view
- Glide for image loading

#### Videos

**Component**: ExoPlayer with `PlayerView`

**Features**:
- Default controls enabled
- Auto-play when 70% visible (in feed)
- Thumbnail display before play
- Full-width display (16:9 aspect ratio)

---

## 9. Real-time Features

### 9.1 Like Count Updates

**Implementation**: `listenToLikeCount()` in `SocialRepository`

**Usage**:
```kotlin
val listener = repository.listenToLikeCount(postId) { count ->
    // Update UI with new count
    likeCountTextView.text = count.toString()
}

// Clean up
override fun onDestroyView() {
    listener.remove()
}
```

**Firestore Listener**:
- Listens to `posts/{postId}` document
- Updates when `likeCount` field changes

### 9.2 Comment Count Updates

**Implementation**: `listenToCommentCount()` in `SocialRepository`

**Usage**:
```kotlin
val listener = repository.listenToCommentCount(postId) { count ->
    commentCountTextView.text = count.toString()
}
```

### 9.3 Comment List Updates

**Implementation**: `listenToComments()` in `SocialRepository`

**Usage**:
```kotlin
val listener = repository.listenToComments(postId) { comments ->
    commentsAdapter.submitList(comments)
}
```

**Note**: Real-time comment updates work best for initial load. For pagination, use `getComments()` with `lastVisibleDoc`.

---

## 10. Error Handling and Edge Cases

### 10.1 Network Failures

**Handling**:
- Show error message in UI
- Allow retry
- Store failed upload state in `UploadStateManager`
- Show retry button in global progress bar

**Example**:
```kotlin
repository.fetchInitialPosts(
    societyId = societyId,
    onSuccess = { posts, lastDoc -> /* Update UI */ },
    onError = { exception ->
        _error.value = "Failed to load posts: ${exception.message}"
        // Show error state
    }
)
```

### 10.2 Upload Failures

**Handling**:
- `UploadStateManager.setError(message)` called
- Global progress bar shows error state
- Retry button appears
- User can retry upload

### 10.3 Permission Denials

**Handling**:
- Check permissions before media selection
- Request permissions if needed
- Show error message if denied

### 10.4 Empty States

**Feed Empty State**:
- Icon: `ic_empty_posts`
- Message: "No posts yet. Be the first to share!"
- Action: "Create Post" button

**Comments Empty State**:
- Message: "No comments yet"
- Shown when comments list is empty

### 10.5 Loading States

**Feed Loading**:
- ProgressBar shown during initial load
- Skeleton loading (if implemented)

**Comments Loading**:
- ProgressBar shown during load
- Disabled send button during upload

---

## 11. Security Rules (Firebase)

### 11.1 Firestore Rules

**Recommended Rules**:
```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    // Posts collection
    match /posts/{postId} {
      // Allow read for authenticated users in the same society
      allow read: if request.auth != null && 
                    resource.data.societyId == get(/databases/$(database)/documents/users/$(request.auth.uid)).data.societyId;
      
      // Allow create for authenticated users
      allow create: if request.auth != null && 
                       request.resource.data.societyId == get(/databases/$(database)/documents/users/$(request.auth.uid)).data.societyId &&
                       request.resource.data.authorId == request.auth.uid;
      
      // Allow update only for likeCount and commentCount (increments)
      allow update: if request.auth != null && 
                       resource.data.societyId == get(/databases/$(database)/documents/users/$(request.auth.uid)).data.societyId &&
                       request.resource.data.diff(resource.data).unchangedKeys().hasAll(['postId', 'societyId', 'authorId', 'author', 'type', 'caption', 'media', 'hashtags', 'createdAt']);
      
      // Likes subcollection
      match /likes/{userId} {
        allow read: if request.auth != null;
        allow create: if request.auth != null && request.auth.uid == userId;
        allow delete: if request.auth != null && request.auth.uid == userId;
      }
      
      // Comments subcollection
      match /comments/{commentId} {
        allow read: if request.auth != null;
        allow create: if request.auth != null && 
                         request.resource.data.userId == request.auth.uid;
        allow update: if false; // Comments cannot be edited
        allow delete: if request.auth != null && 
                         resource.data.userId == request.auth.uid;
      }
    }
  }
}
```

### 11.2 Storage Rules

**Recommended Rules**:
```javascript
rules_version = '2';
service firebase.storage {
  match /b/{bucket}/o {
    match /posts/{societyId}/{postId}/{allPaths=**} {
      // Allow read for authenticated users in the same society
      allow read: if request.auth != null;
      
      // Allow write for authenticated users in the same society
      allow write: if request.auth != null && 
                      request.resource.metadata.societyId == societyId;
    }
  }
}
```

### 11.3 Realtime Database Rules

**Recommended Rules**:
```json
{
  "rules": {
    "users": {
      "$userId": {
        ".read": "auth != null",
        ".write": "auth != null && auth.uid == $userId"
      }
    },
    "user_tokens": {
      "$societyId": {
        "$userId": {
          ".read": "auth != null",
          ".write": "auth != null && auth.uid == $userId"
        }
      }
    },
    "notification_queue": {
      ".read": false,
      ".write": "auth != null"
    }
  }
}
```

---

## 12. iOS Implementation Notes

### 12.1 Swift Equivalents

#### Data Classes

**Kotlin**:
```kotlin
data class SocialPost(
    val postId: String = "",
    val societyId: String = "",
    // ...
)
```

**Swift**:
```swift
struct SocialPost: Codable {
    var postId: String = ""
    var societyId: String = ""
    // ...
}
```

#### Firestore Timestamp

**Kotlin**:
```kotlin
val createdAt: Timestamp? = null
```

**Swift**:
```swift
var createdAt: Timestamp? = nil
```

### 12.2 Firestore SDK Usage

#### Fetch Posts

**Kotlin**:
```kotlin
firestore.collection("posts")
    .whereEqualTo("societyId", societyId)
    .orderBy("createdAt", Query.Direction.DESCENDING)
    .limit(10)
    .get()
```

**Swift**:
```swift
db.collection("posts")
    .whereField("societyId", isEqualTo: societyId)
    .order(by: "createdAt", descending: true)
    .limit(to: 10)
    .getDocuments { snapshot, error in
        // Handle result
    }
```

#### Real-time Listener

**Kotlin**:
```kotlin
firestore.collection("posts")
    .document(postId)
    .addSnapshotListener { snapshot, error ->
        // Handle update
    }
```

**Swift**:
```swift
db.collection("posts")
    .document(postId)
    .addSnapshotListener { snapshot, error in
        // Handle update
    }
```

### 12.3 Storage Upload

**Kotlin**:
```kotlin
val ref = storage.reference.child("posts/$societyId/$postId/media_0.jpg")
ref.putFile(uri).await()
val downloadUrl = ref.downloadUrl.await()
```

**Swift**:
```swift
let ref = storage.reference().child("posts/\(societyId)/\(postId)/media_0.jpg")
ref.putFile(from: fileURL) { metadata, error in
    ref.downloadURL { url, error in
        // Handle URL
    }
}
```

### 12.4 FCM Notification Handling

**Swift**:
```swift
func userNotificationCenter(_ center: UNUserNotificationCenter,
                           didReceive response: UNNotificationResponse,
                           withCompletionHandler completionHandler: @escaping () -> Void) {
    let userInfo = response.notification.request.content.userInfo
    let postId = userInfo["postId"] as? String
    let notificationType = userInfo["type"] as? String
    
    if notificationType == "new_post", let postId = postId {
        // Navigate to post detail
        navigateToPostDetail(postId: postId)
    }
    
    completionHandler()
}
```

### 12.5 Universal Links (Deep Linking)

**Info.plist**:
```xml
<key>CFBundleURLTypes</key>
<array>
    <dict>
        <key>CFBundleURLSchemes</key>
        <array>
            <string>livein</string>
        </array>
        <key>CFBundleURLName</key>
        <string>com.livein.tenant</string>
    </dict>
</array>
```

**Associated Domains** (for App Links):
```
applinks:livein.app
```

**AppDelegate**:
```swift
func application(_ application: UIApplication,
                continue userActivity: NSUserActivity,
                restorationHandler: @escaping ([UIUserActivityRestoring]?) -> Void) -> Bool {
    guard userActivity.activityType == NSUserActivityTypeBrowsingWeb,
          let url = userActivity.webpageURL else {
        return false
    }
    
    // Parse URL: livein://post/{societyId}/{postId}
    if url.scheme == "livein", url.host == "post" {
        let pathComponents = url.pathComponents
        if pathComponents.count >= 3 {
            let societyId = pathComponents[1]
            let postId = pathComponents[2]
            navigateToPostDetail(postId: postId)
            return true
        }
    }
    
    return false
}
```

### 12.6 UI Component Equivalents

| Android | iOS |
|---------|-----|
| `RecyclerView` | `UICollectionView` or `UITableView` |
| `ViewPager2` | `UIPageViewController` |
| `ExoPlayer` | `AVPlayer` / `AVPlayerViewController` |
| `BottomSheetDialogFragment` | `UISheetPresentationController` (iOS 15+) or custom modal |
| `MaterialButton` | `UIButton` with custom styling |
| `TextInputLayout` | `UITextField` with custom styling |
| `FloatingActionButton` | `UIButton` with custom styling |

### 12.7 Media Compression

**Image Compression** (iOS):
```swift
func compressImage(_ image: UIImage) -> Data? {
    var compression: CGFloat = 0.9
    var imageData = image.jpegData(compressionQuality: compression)
    
    while let data = imageData, data.count > 200 * 1024 && compression > 0.4 {
        compression -= 0.05
        imageData = image.jpegData(compressionQuality: compression)
    }
    
    return imageData
}
```

**Video Compression** (iOS):
- Use `AVAssetExportSession` with `AVAssetExportPresetMediumQuality` or custom settings
- Set `outputFileType` to `.mp4`
- Configure `videoComposition` for resolution/bitrate

---

## Appendix: Quick Reference

### Firestore Collections
- `posts/{postId}` - Main posts collection
- `posts/{postId}/likes/{userId}` - Likes subcollection
- `posts/{postId}/comments/{commentId}` - Comments subcollection

### Storage Paths
- `posts/{societyId}/{postId}/media_{index}.jpg` - Images
- `posts/{societyId}/{postId}/video_{index}.mp4` - Videos
- `posts/{societyId}/{postId}/thumb_{index}.jpg` - Video thumbnails

### Realtime Database Paths
- `users/{userId}/societyId` - User society membership
- `user_tokens/{societyId}/{userId}` - FCM tokens
- `notification_queue/{notificationId}` - Notification queue

### Key Constants
- **Page Size (Posts)**: 10
- **Page Size (Comments)**: 20
- **Max Caption Length**: 500 characters
- **Max Comment Length**: 500 characters
- **Image Max Size**: 200KB
- **Video Max Resolution**: 1280x720 (720p)
- **Video Bitrate**: 2 Mbps

---

**Document Version**: 1.0  
**Last Updated**: 2024-12-29  
**Platform**: Android (Kotlin)  
**Target Platform**: iOS (Swift)

