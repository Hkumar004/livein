package com.livein.tenant.home.ui.viewmodels

import android.annotation.SuppressLint
import android.app.Application
import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.livein.tenant.core.utils.ImageCompressor
import com.livein.tenant.core.utils.VideoCompressor
import com.livein.tenant.home.data.model.Author
import com.livein.tenant.home.data.model.LocalMedia
import com.livein.tenant.home.data.model.MediaItem
import com.livein.tenant.home.data.model.MediaType
import com.livein.tenant.home.data.model.SocialPost
import com.livein.tenant.core.utils.VideoThumbnailGenerator

class CreatePostViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val storage = FirebaseStorage.getInstance()

    private var societyId: String? = null

    private val _localMedia = MutableLiveData<List<LocalMedia>>(emptyList())
    val localMedia: LiveData<List<LocalMedia>> = _localMedia

    private val _posting = MutableLiveData(false)
    val posting: LiveData<Boolean> = _posting

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    private val _postCreated = MutableLiveData<Unit>()
    val postCreated: LiveData<Unit> = _postCreated

    init {
        fetchSocietyId()
    }

    // Society ID

    private fun fetchSocietyId() {
        val uid = auth.currentUser?.uid ?: return

        FirebaseDatabase.getInstance()
            .getReference("users")
            .child(uid)
            .child("societyId")
            .get()
            .addOnSuccessListener {
                societyId = it.getValue(String::class.java)
            }
            .addOnFailureListener {
                _error.value = "Failed to load society"
            }
    }

    // Media

    fun setLocalMedia(uris: List<Uri>, isVideo: Boolean) {
        _localMedia.value = uris.map {
            LocalMedia(
                uri = it,
                type = if (isVideo) MediaType.VIDEO else MediaType.IMAGE
            )
        }
    }

    // Create Post

    fun createPost(caption: String, authorName: String) {
        val uid = auth.currentUser?.uid ?: return
        val society = societyId ?: run {
            _error.value = "Society not loaded yet"
            return
        }

        val mediaList = _localMedia.value.orEmpty()
        val hashtags = extractHashtags(caption)

        _posting.value = true

        val postRef = firestore.collection("posts").document()
        val postId = postRef.id

        if (mediaList.isEmpty()) {
            savePost(
                postRef,
                caption,
                uid,
                society,
                authorName,
                emptyList(),
                "text",
                hashtags
            )
            return
        }

        uploadMediaSequentially(
            postId = postId,
            societyId = society,
            mediaList = mediaList
        ) { uploadedMedia, postType ->
            savePost(
                postRef,
                caption,
                uid,
                society,
                authorName,
                uploadedMedia,
                postType,
                hashtags
            )
        }
    }

    // Upload Media

    private fun uploadMediaSequentially(
        postId: String,
        societyId: String,
        mediaList: List<LocalMedia>,
        onComplete: (List<MediaItem>, String) -> Unit
    ) {
        val uploaded = mutableListOf<MediaItem>()
        var index = 0
        val context = getApplication<Application>()

        fun fail(msg: String) {
            _posting.value = false
            _error.value = msg
        }

        @SuppressLint("RestrictedApi")
        fun uploadNext() {
            if (index >= mediaList.size) {
                val type =
                    if (mediaList.any { it.type == MediaType.VIDEO }) "video" else "image"
                onComplete(uploaded, type)
                return
            }

            val media = mediaList[index]
            val ext = if (media.type == MediaType.VIDEO) "mp4" else "jpg"

            val ref = storage.reference
                .child("posts/$societyId/$postId/media_$index.$ext")

            if (media.type == MediaType.IMAGE) {

                val compressedFile =
                    ImageCompressor.compress(context, media.uri)

                ref.putFile(compressedFile.toUri())
                    .continueWithTask { ref.downloadUrl }
                    .addOnSuccessListener { uri ->
                        uploaded.add(MediaItem(uri.toString(), "image"))
                        index++
                        uploadNext()
                    }
                    .addOnFailureListener {
                        fail("Image upload failed")
                    }

            } else {

                VideoCompressor.compress(
                    context = context,
                    inputUri = media.uri,
                    onSuccess = { compressedVideoUri ->

                        val thumbnailFile =
                            VideoThumbnailGenerator.generate(context, compressedVideoUri)

                        val videoRef = storage.reference
                            .child("posts/$societyId/$postId/video_$index.mp4")

                        val thumbRef = storage.reference
                            .child("posts/$societyId/$postId/thumb_$index.jpg")

                        // Upload video first
                        videoRef.putFile(compressedVideoUri)
                            .continueWithTask { videoRef.downloadUrl }
                            .addOnSuccessListener { videoUrl ->

                                // Upload thumbnail
                                thumbRef.putFile(thumbnailFile.toUri())
                                    .continueWithTask { thumbRef.downloadUrl }
                                    .addOnSuccessListener { thumbUrl ->

                                        uploaded.add(
                                            MediaItem(
                                                url = videoUrl.toString(),
                                                type = "video",
                                                thumbnailUrl = thumbUrl.toString()
                                            )
                                        )

                                        index++
                                        uploadNext()
                                    }
                            }
                            .addOnFailureListener {
                                fail("Video upload failed")
                            }
                    },
                    onFailure = {
                        fail("Video compression failed")
                    }
                )
            }
        }

        uploadNext()
    }

    // Save Post

    private fun savePost(
        postRef: DocumentReference,
        caption: String,
        authorId: String,
        societyId: String,
        authorName: String,
        media: List<MediaItem>,
        postType: String,
        hashtags: List<String>
    ) {
        val post = SocialPost(
            postId = postRef.id,
            societyId = societyId,
            authorId = authorId,
            author = Author(name = authorName),
            type = postType,
            caption = caption,
            media = media,
            hashtags = hashtags,
            likeCount = 0,
            commentCount = 0,
            createdAt = Timestamp.now()
        )

        postRef.set(post)
            .addOnSuccessListener {
                _posting.value = false
                _postCreated.value = Unit
            }
            .addOnFailureListener {
                _posting.value = false
                _error.value = "Failed to create post"
            }
    }

    private fun extractHashtags(text: String): List<String> {
        return Regex("#(\\w+)")
            .findAll(text)
            .map { it.value.lowercase() }
            .distinct()
            .toList()
    }

    fun clearError() {
        _error.value = null
    }
}
