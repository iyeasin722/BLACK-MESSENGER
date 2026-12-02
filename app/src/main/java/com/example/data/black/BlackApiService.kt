package com.example.data.black

import com.example.call.model.BlackCallHistoryDto
import com.example.call.model.BlackPeerUserDto
import com.example.call.model.EndCallRestRequest
import com.example.call.model.EndCallRestResponse
import com.example.call.model.IceServersResponse
import okhttp3.RequestBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface BlackApiService {

    @POST("/api/v1/auth/register")
    suspend fun register(@Body request: BlackRegisterRequest): BlackAuthResponse

    @POST("/api/v1/auth/login")
    suspend fun login(@Body request: BlackLoginRequest): BlackAuthResponse

    @GET("/api/v1/conversations")
    suspend fun getConversations(
        @Header("Authorization") bearerToken: String
    ): List<BlackConversationDto>

    @GET("/api/v1/conversations/{conversationId}/messages")
    suspend fun getMessages(
        @Header("Authorization") bearerToken: String,
        @Path("conversationId") conversationId: String,
        @Query("limit") limit: Int = 50
    ): List<BlackMessageDto>

    @POST("/api/v1/messages")
    suspend fun sendMessage(
        @Header("Authorization") bearerToken: String,
        @Body request: BlackSendMessageRequest
    ): BlackMessageDto

    @POST("/api/v1/uploads/init")
    suspend fun initResumableUpload(
        @Header("Authorization") bearerToken: String,
        @Body request: UploadInitRequest
    ): UploadInitResponse

    @PATCH("/api/v1/uploads/{uploadId}/chunk")
    suspend fun uploadChunk(
        @Header("Authorization") bearerToken: String,
        @Path("uploadId") uploadId: String,
        @Header("X-Chunk-Index") chunkIndex: Int,
        @Header("Content-Range") contentRange: String,
        @Body chunkBody: RequestBody
    ): UploadChunkResponse

    @POST("/api/v1/uploads/{uploadId}/complete")
    suspend fun completeUpload(
        @Header("Authorization") bearerToken: String,
        @Path("uploadId") uploadId: String
    ): UploadCompleteResponse

    @POST("/api/v1/moderation/block")
    suspend fun blockUser(
        @Header("Authorization") bearerToken: String,
        @Body request: BlockUserRequest
    )

    @POST("/api/v1/moderation/report")
    suspend fun reportAbuse(
        @Header("Authorization") bearerToken: String,
        @Body request: ReportAbuseRequest
    )

    @GET("/api/v1/users/search")
    suspend fun searchUsers(
        @Header("Authorization") bearerToken: String,
        @Query("q") query: String = ""
    ): List<BlackPeerUserDto>

    @GET("/api/v1/calls/ice-servers")
    suspend fun getIceServers(
        @Header("Authorization") bearerToken: String
    ): IceServersResponse

    @GET("/api/v1/calls/history")
    suspend fun getCallHistory(
        @Header("Authorization") bearerToken: String
    ): List<BlackCallHistoryDto>

    @POST("/api/v1/calls/{callId}/end")
    suspend fun endCallRest(
        @Header("Authorization") bearerToken: String,
        @Path("callId") callId: String,
        @Body request: EndCallRestRequest
    ): EndCallRestResponse
}
