package com.example.data.instagram

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class IgProfileResponse(
    @Json(name = "id") val id: String,
    @Json(name = "username") val username: String? = null,
    @Json(name = "account_type") val accountType: String? = null
)

@JsonClass(generateAdapter = true)
data class IgMediaListResponse(
    @Json(name = "data") val data: List<IgMediaItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class IgMediaItem(
    @Json(name = "id") val id: String,
    @Json(name = "caption") val caption: String? = null,
    @Json(name = "media_type") val mediaType: String? = null,
    @Json(name = "media_product_type") val mediaProductType: String? = null,
    @Json(name = "thumbnail_url") val thumbnailUrl: String? = null,
    @Json(name = "media_url") val mediaUrl: String? = null,
    @Json(name = "permalink") val permalink: String? = null,
    @Json(name = "timestamp") val timestamp: String? = null
)

@JsonClass(generateAdapter = true)
data class IgCursors(
    @Json(name = "before") val before: String? = null,
    @Json(name = "after") val after: String? = null
)

@JsonClass(generateAdapter = true)
data class IgPaging(
    @Json(name = "cursors") val cursors: IgCursors? = null,
    @Json(name = "next") val next: String? = null
)

@JsonClass(generateAdapter = true)
data class IgCommentListResponse(
    @Json(name = "data") val data: List<IgCommentItem> = emptyList(),
    @Json(name = "paging") val paging: IgPaging? = null
)

@JsonClass(generateAdapter = true)
data class IgCommentItem(
    @Json(name = "id") val id: String,
    @Json(name = "text") val text: String? = null,
    @Json(name = "username") val username: String? = null,
    @Json(name = "timestamp") val timestamp: String? = null
)

@JsonClass(generateAdapter = true)
data class PrivateReplyRecipient(
    @Json(name = "comment_id") val commentId: String
)

@JsonClass(generateAdapter = true)
data class PrivateReplyMessage(
    @Json(name = "text") val text: String
)

@JsonClass(generateAdapter = true)
data class PrivateReplyRequest(
    @Json(name = "recipient") val recipient: PrivateReplyRecipient,
    @Json(name = "message") val message: PrivateReplyMessage
)

@JsonClass(generateAdapter = true)
data class PrivateReplyResponse(
    @Json(name = "recipient_id") val recipientId: String? = null,
    @Json(name = "message_id") val messageId: String? = null
)

@JsonClass(generateAdapter = true)
data class PublicCommentReplyResponse(
    @Json(name = "id") val id: String? = null
)

@JsonClass(generateAdapter = true)
data class IgParticipant(
    @Json(name = "id") val id: String? = null,
    @Json(name = "username") val username: String? = null
)

@JsonClass(generateAdapter = true)
data class IgParticipantsWrapper(
    @Json(name = "data") val data: List<IgParticipant> = emptyList()
)

@JsonClass(generateAdapter = true)
data class IgMessageItem(
    @Json(name = "id") val id: String? = null,
    @Json(name = "from") val from: IgParticipant? = null,
    @Json(name = "created_time") val createdTime: String? = null
)

@JsonClass(generateAdapter = true)
data class IgMessagesWrapper(
    @Json(name = "data") val data: List<IgMessageItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class IgConversationItem(
    @Json(name = "id") val id: String,
    @Json(name = "participants") val participants: IgParticipantsWrapper? = null,
    @Json(name = "messages") val messages: IgMessagesWrapper? = null
)

@JsonClass(generateAdapter = true)
data class IgConversationListResponse(
    @Json(name = "data") val data: List<IgConversationItem> = emptyList(),
    @Json(name = "paging") val paging: IgPaging? = null
)

interface InstagramGraphApi {

    @GET("me")
    suspend fun getProfile(
        @Header("Authorization") bearerToken: String,
        @Query("fields") fields: String = "id,username,account_type"
    ): IgProfileResponse

    @GET("me/media")
    suspend fun getUserMedia(
        @Header("Authorization") bearerToken: String,
        @Query("fields") fields: String = "id,caption,media_type,media_product_type,thumbnail_url,media_url,permalink,timestamp",
        @Query("limit") limit: Int = 25
    ): IgMediaListResponse

    @GET("{mediaId}/comments")
    suspend fun getMediaComments(
        @Header("Authorization") bearerToken: String,
        @Path("mediaId") mediaId: String,
        @Query("fields") fields: String = "id,text,username,timestamp",
        @Query("limit") limit: Int = 50,
        @Query("after") after: String? = null
    ): IgCommentListResponse

    @POST("{igUserId}/messages")
    suspend fun sendPrivateReply(
        @Header("Authorization") bearerToken: String,
        @Path("igUserId") igUserId: String,
        @Body request: PrivateReplyRequest
    ): PrivateReplyResponse

    @POST("{commentId}/replies")
    suspend fun sendPublicCommentReply(
        @Header("Authorization") bearerToken: String,
        @Path("commentId") commentId: String,
        @Query("message") message: String
    ): PublicCommentReplyResponse

    @GET("{igUserId}/conversations")
    suspend fun getConversations(
        @Header("Authorization") bearerToken: String,
        @Path("igUserId") igUserId: String,
        @Query("platform") platform: String = "instagram",
        @Query("fields") fields: String = "participants{id,username},messages.limit(10){from,created_time}",
        @Query("limit") limit: Int = 50,
        @Query("after") after: String? = null
    ): IgConversationListResponse

    companion object {
        const val DEFAULT_BASE_URL = "https://graph.instagram.com/v26.0/"
        private val ALLOWED_HOSTS = setOf("graph.instagram.com")

        fun create(baseUrl: String = DEFAULT_BASE_URL): InstagramGraphApi {
            val moshi = Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()

            val hostAllowlistInterceptor = okhttp3.Interceptor { chain ->
                val request = chain.request()
                val scheme = request.url.scheme.lowercase()
                val host = request.url.host.lowercase()
                if (scheme != "https" || host !in ALLOWED_HOSTS) {
                    throw java.io.IOException("Blocked outbound request to untrusted endpoint: $scheme://$host")
                }
                chain.proceed(request)
            }

            val logging = HttpLoggingInterceptor().apply {
                redactHeader("Authorization")
                redactHeader("Cookie")
                level = if (com.example.BuildConfig.DEBUG) {
                    HttpLoggingInterceptor.Level.BASIC
                } else {
                    HttpLoggingInterceptor.Level.NONE
                }
            }

            val okHttp = OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .connectionSpecs(listOf(okhttp3.ConnectionSpec.MODERN_TLS))
                .followRedirects(false)
                .followSslRedirects(false)
                .addInterceptor(hostAllowlistInterceptor)
                .addInterceptor(logging)
                .build()

            return Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(okHttp)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(InstagramGraphApi::class.java)
        }
    }
}
