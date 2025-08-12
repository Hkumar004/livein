package com.livein.tenant.bookings.ui.activities

import com.livein.tenant.bookings.data.model.CaptureRequest
import com.livein.tenant.bookings.data.model.CaptureResponse
import com.livein.tenant.bookings.data.model.TransferRequest
import com.livein.tenant.bookings.data.model.TransferResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Path

interface RazorpayApiService {
    @Headers("Content-Type: application/json")
    @POST("payments/{paymentId}/transfers")
    suspend fun createTransfer(
        @Path("paymentId") paymentId: String,
        @Body transferRequest: TransferRequest,
        @Header("Authorization") authHeader: String
    ): Response<TransferResponse>

    // Add capture payment endpoint
    @Headers("Content-Type: application/json")
    @POST("payments/{paymentId}/capture")
    suspend fun capturePayment(
        @Path("paymentId") paymentId: String,
        @Body captureRequest: CaptureRequest,
        @Header("Authorization") authHeader: String
    ): Response<CaptureResponse>
}
