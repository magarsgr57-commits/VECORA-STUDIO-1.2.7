package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val username: String = "Creator",
  val vexoraHandle: String = "Vexora_001",
  val photoUrl: String? = null,
  val membershipTier: String = "FREE",
  val language: String = "EN",
  val themeMode: String = "DARK",
  val defaultExportQuality: String = "1080p",
  val defaultFps: Long = 30L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudProjectRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val title: String = "Untitled Edit",
  val durationMs: Long = 0L,
  val aspectRatio: String = "9:16",
  val clipCount: Long = 0L,
  val thumbnailUri: String? = null,
  val timelineSummary: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudFavoriteAsset(
  @DocumentId val id: String = "",
  val userId: String = "",
  val itemType: String = "LUT",
  val itemId: String = "",
  val itemName: String = "",
  val configJson: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudExportRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val projectTitle: String = "",
  val resolution: String = "1080p",
  val fps: Long = 30L,
  val format: String = "MP4",
  val codec: String = "H264",
  val fileSizeBytes: Long = 0L,
  val durationMs: Long = 0L,
  val outputUri: String = "",
  val status: String = "COMPLETED",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudPurchaseRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val productId: String = "",
  val orderId: String = "",
  val purchaseToken: String = "",
  val verificationStatus: String = "PENDING_VERIFICATION",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)
