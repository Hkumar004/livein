package com.livein.tenant.bookings.ui.activities

import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.livein.tenant.bookings.data.model.CaptureRequest
import com.livein.tenant.bookings.data.model.TransferDetail
import com.livein.tenant.bookings.data.model.TransferRequest
import com.livein.tenant.bookings.databinding.ActivityConfirmBookingBinding
import com.livein.tenant.core.utils.SharedPrefManager
import com.razorpay.Checkout
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import okhttp3.Credentials
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

class ConfirmBookingActivity : AppCompatActivity(), PaymentResultWithDataListener {

    private lateinit var binding: ActivityConfirmBookingBinding

    // Variables to store facility and booking details
    private var facilityId: String = ""
    private var facilityName: String = ""
    private var facilityLocation: String = ""
    private var bookingDate: String = ""
    private var amount: Int = 0

    // User and society information
    private var societyId: String = ""
    private var societyAccountId: String = ""
    private var userId: String = ""
    private var userName: String = ""
    private var flatDetails: String = ""
    private lateinit var contactNo: String

    // Razorpay credentials
    private lateinit var keyIdGlobal: String
    private lateinit var keySecretGlobal: String


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityConfirmBookingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        Checkout.preload(applicationContext)

        // Get data from intent
        facilityId = intent.getStringExtra("facility_id") ?: ""
        facilityName = intent.getStringExtra("facility_name") ?: ""
        facilityLocation = intent.getStringExtra("facility_location") ?: ""
        bookingDate = intent.getStringExtra("booking_date") ?: ""
        amount = intent.getIntExtra("amount", 0)

        // Get user and society data
        userId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        societyId = SharedPrefManager.getString("societyId")
        societyAccountId = SharedPrefManager.getString("societyAccountId")
        userName = SharedPrefManager.getString("userName")
        flatDetails = SharedPrefManager.getString("flatDetails")
        contactNo = SharedPrefManager.getString("contactNo")

        // Fetch society account ID if not already in SharedPreferences
        if (societyAccountId.isEmpty()) {
            fetchSocietyAccountId(societyId)
        }

        setupUI()

        binding.imgBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        binding.btnConfirmBooking.setOnClickListener {
            fetchRazorpayCredentialsAndPay()
        }
    }

    private fun setupUI() {
        binding.textFacilityName.text = facilityName
        binding.textFacilityLocation.text = facilityLocation
        binding.textFacilityDate.text = formatDate(bookingDate)
        binding.textFacilityAmount.text = "₹$amount"
    }

    private fun formatDate(dateString: String): String {
        try {
            val inputFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val outputFormat = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault())
            val date = inputFormat.parse(dateString)
            return outputFormat.format(date ?: Date())
        } catch (e: Exception) {
            return dateString
        }
    }

    private fun startRazorpayPayment() {
        try {
            val checkout = Checkout()
            checkout.setKeyID(keyIdGlobal)
            val amountInPaise = amount * 100

            val options = JSONObject().apply {
                put("name", "Livein Societies")
                put("description", "Booking for $facilityName on $bookingDate")
                put("currency", "INR")
                put("amount", amountInPaise)
                put("notes", JSONObject().apply {
                    put("society_id", societyId)
                    put("facility_id", facilityId)
                    put("booking_date", bookingDate)
                    put("flat_details", flatDetails)
                })
                put("prefill", JSONObject().apply {
                    put("name", userName)
                    put("contact", contactNo)
                    put("email", FirebaseAuth.getInstance().currentUser?.email ?: "nomailfound@gmail.com")
                })
            }

            checkout.open(this, options)
        } catch (e: Exception) {
            Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            Log.d("Razorpay Payment", "Error: ${e.message}")
        }
    }

    override fun onPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
        Log.d("ConfirmBookingActivity", "Payment successful: $razorpayPaymentId")

        // First capture the payment, then do the transfer
        if (!razorpayPaymentId.isNullOrEmpty()) {
            capturePayment(razorpayPaymentId, amount * 100)
        }
    }

    private fun capturePayment(paymentId: String, amountInPaise: Int) {
        lifecycleScope.launch {
            try {
                val captureRequest = CaptureRequest(
                    amount = amountInPaise,
                    currency = "INR"
                )

                val authHeader = Credentials.basic(keyIdGlobal, keySecretGlobal)
                val response = RetrofitClient.razorpayApiService.capturePayment(
                    paymentId,
                    captureRequest,
                    authHeader
                )

                if (response.isSuccessful) {
                    // Now initiate transfer to society account
                    initiateTransferToSociety(paymentId, amountInPaise)
                } else {
                    val errorBody = response.errorBody()?.string()
                    Toast.makeText(this@ConfirmBookingActivity, "Payment capture failed", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@ConfirmBookingActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun initiateTransferToSociety(paymentId: String, amountInPaise: Int) {
        lifecycleScope.launch {
            try {
                val transferDetail = TransferDetail(
                    account = societyAccountId,
                    amount = amountInPaise,
                    currency = "INR",
                    notes = mapOf(
                        "society_id" to societyId,
                        "user_id" to userId,
                        "facility_id" to facilityId,
                        "booking_date" to bookingDate
                    )
                )

                val transferRequest = TransferRequest(transfers = listOf(transferDetail))
                val authHeader = Credentials.basic(keyIdGlobal, keySecretGlobal)

                val response = RetrofitClient.razorpayApiService.createTransfer(
                    paymentId,
                    transferRequest,
                    authHeader
                )

                if (response.isSuccessful) {
                    // Update booking in database after successful transfer
                    saveBookingToDatabase(paymentId)
                } else {
                    val errorBody = response.errorBody()?.string()
                    Toast.makeText(this@ConfirmBookingActivity, "Transfer failed", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@ConfirmBookingActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun saveBookingToDatabase(paymentId: String) {
        val bookingData = mapOf(
            "date" to bookingDate,
            "status" to "booked",
            "payment_id" to paymentId,
            "payment_time" to SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        )

        val bookingRef = FirebaseDatabase.getInstance().getReference("facilities")
            .child(societyId)
            .child(facilityId)
            .child("bookings")
            .child(userId)

        bookingRef.push().setValue(bookingData)
            .addOnSuccessListener {
                // Show success message and update UI
                showBookingConfirmation()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Error saving booking: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun showBookingConfirmation() {
        binding.btnConfirmBooking.visibility = View.GONE
        binding.textBookingConfirmation.visibility = View.VISIBLE
        Toast.makeText(this, "Facility booked successfully!", Toast.LENGTH_LONG).show()
    }

    override fun onPaymentError(errorCode: Int, message: String?, paymentData: PaymentData?) {
        Toast.makeText(this, "Payment Failed: $message", Toast.LENGTH_LONG).show()
    }

    private fun fetchSocietyAccountId(societyId: String) {
        val databaseRef = FirebaseDatabase.getInstance().getReference("societies").child(societyId)
        databaseRef.child("account_id").get().addOnSuccessListener { snapshot ->
            if (snapshot.exists()) {
                val accountId = snapshot.getValue(String::class.java)
                if (!accountId.isNullOrEmpty()) {
                    SharedPrefManager.putString("societyAccountId", accountId)
                    societyAccountId = accountId
                }
            }
        }
    }

    private fun fetchRazorpayCredentialsAndPay() {
        lifecycleScope.launch {
            try {
                // Show loading if needed
                binding.btnConfirmBooking.isEnabled = false

                // Fetch credentials from Firebase
                val snapshot = FirebaseDatabase.getInstance()
                    .getReference("super")
                    .get()
                    .await()

                if (snapshot.exists()) {
                    keyIdGlobal = snapshot.child("razorpay_key_id").getValue(String::class.java) ?: ""
                    keySecretGlobal = snapshot.child("key_secret").getValue(String::class.java) ?: ""

                    Log.d("ConfirmBookingActivity", "Razorpay credentials fetched successfully")

                    // Start payment once credentials are available
                    startRazorpayPayment()
                } else {
                    binding.btnConfirmBooking.isEnabled = true
                    Toast.makeText(this@ConfirmBookingActivity,
                        "Payment configuration not found",
                        Toast.LENGTH_SHORT).show()
                    Log.e("ConfirmBookingActivity", "Razorpay credentials not found in Firebase")
                }
            } catch (e: Exception) {
                binding.btnConfirmBooking.isEnabled = true
                Toast.makeText(this@ConfirmBookingActivity,
                    "Error fetching payment configuration: ${e.message}",
                    Toast.LENGTH_SHORT).show()
                Log.e("ConfirmBookingActivity", "Error fetching Razorpay credentials: ${e.message}")
            }
        }
    }

}
