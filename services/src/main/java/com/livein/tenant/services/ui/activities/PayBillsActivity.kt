package com.livein.tenant.services.ui.activities

import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.services.R
import com.livein.tenant.services.data.model.Bill
import com.livein.tenant.services.data.model.CaptureRequest
import com.livein.tenant.services.data.model.TransferDetail
import com.livein.tenant.services.data.model.TransferRequest
import com.livein.tenant.services.databinding.ActivityPayBillsBinding
import com.livein.tenant.services.ui.viewmodels.PayBillsViewModel
import com.livein.tenant.shared.adapters.GenericAdapter
import com.razorpay.Checkout
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import okhttp3.Credentials
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PayBillsActivity : AppCompatActivity(), PaymentResultWithDataListener {

    private lateinit var binding: ActivityPayBillsBinding
    private val viewModel: PayBillsViewModel by lazy {
        androidx.lifecycle.ViewModelProvider(this)[PayBillsViewModel::class.java]
    }

    private var currentBill: Bill? = null
    private lateinit var unpaidBillsAdapter: GenericAdapter<Bill>
    private lateinit var paidBillsAdapter: GenericAdapter<Bill>
    private lateinit var billType: String
    private lateinit var societyId: String
    private lateinit var societyAccountId: String
    private lateinit var userId: String
    private lateinit var userName: String
    private lateinit var flatDetails: String
    private lateinit var contactNo: String
    private var isBillsAvailable: Boolean = false
    private var isTransactionsAvailable: Boolean = false
    private lateinit var keyIdGlobal: String
    private lateinit var keySecretGlobal: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPayBillsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        Checkout.preload(applicationContext)

        userId = FirebaseAuth.getInstance().currentUser?.uid!!
        societyId = SharedPrefManager.getString("societyId")
        societyAccountId = SharedPrefManager.getString("societyAccountId")
        userName = SharedPrefManager.getString("userName")
        flatDetails = SharedPrefManager.getString("flatDetails")
        billType = SharedPrefManager.getString("PayBillType")
        contactNo = SharedPrefManager.getString("contactNo")

        fetchSocietyAccountId(societyId)
        setupUI(billType)

        // Fetch bills
        lifecycleScope.launch {
            viewModel.fetchUnpaidBills(userId, billType)
            viewModel.fetchPaidBills(userId, billType)
        }

        lifecycleScope.launch {
            viewModel.unpaidBills.collect { resource ->
                when (resource) {
                    is Resource.Loading -> { /* Optionally show loading */ }
                    is Resource.Success -> { setupUnpaidBillsRecyclerView(resource.data) }
                    is Resource.Error -> {
                        Toast.makeText(this@PayBillsActivity, "Error: ${resource.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        lifecycleScope.launch {
            viewModel.paidBills.collect { resource ->
                when (resource) {
                    is Resource.Loading -> { /* Optionally show loading */ }
                    is Resource.Success -> { setupTransactionsRecyclerView(resource.data) }
                    is Resource.Error -> {
                        Toast.makeText(this@PayBillsActivity, "Error: ${resource.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun setupUI(billType: String) {
        val formattedBillType = billType.replaceFirstChar { it.uppercase() }
        binding.textPageTitlePayBills.text = "$formattedBillType Bill"
        binding.imgBackPayBills.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
    }

    private fun setupUnpaidBillsRecyclerView(unpaidBills: List<Bill>) {
        isBillsAvailable = unpaidBills.isNotEmpty()
        checkIfNoData()
        binding.rvPayBills.layoutManager = LinearLayoutManager(this@PayBillsActivity)
        unpaidBillsAdapter = GenericAdapter(
            context = this@PayBillsActivity,
            layoutResId = R.layout.item_rv_paybill,
            onBind = { view, bill, _ ->
                val textAmount = view.findViewById<TextView>(R.id.text_bill_amount)
                val textDate = view.findViewById<TextView>(R.id.text_bill_date)
                val payNowButton = view.findViewById<com.google.android.material.button.MaterialButton>(R.id.btn_pay_now)
                val icon = view.findViewById<ImageView>(R.id.img_bill_icon)

                textAmount.text = "₹${bill.amount}"
                textDate.text = bill.month.replace("-", " ").capitalize()
                icon.setImageResource(getIconForType(bill.type))

                payNowButton.setOnClickListener {
                    fetchRazorpayCredentialsAndPay(bill)
                }
            },
            onItemClick = { /* Optionally handle item clicks */ }
        )
        binding.rvPayBills.adapter = unpaidBillsAdapter
        unpaidBillsAdapter.data = unpaidBills
    }

    private fun setupTransactionsRecyclerView(paidBills: List<Bill>) {
        isTransactionsAvailable = paidBills.isNotEmpty()
        checkIfNoData()
        binding.rvPayBillsTransactions.layoutManager = LinearLayoutManager(this@PayBillsActivity)
        paidBillsAdapter = GenericAdapter(
            context = this@PayBillsActivity,
            layoutResId = R.layout.item_rv_transaction,
            onBind = { view, bill, _ ->
                val transId = view.findViewById<TextView>(R.id.text_transaction_id)
                val transDateTime = view.findViewById<TextView>(R.id.text_transaction_date_time)
                val transStatus = view.findViewById<TextView>(R.id.text_transaction_status)
                val icon = view.findViewById<ImageView>(R.id.img_transaction_request)

                transId.text = bill.transaction_id
                transDateTime.text = "${bill.transaction_date} ${bill.transaction_time}"
                transStatus.text = if (bill.is_paid) "Paid" else "Not Paid"
                icon.setImageResource(getIconForType(bill.type))
            },
            onItemClick = { /* Optionally handle item clicks */ }
        )
        binding.rvPayBillsTransactions.adapter = paidBillsAdapter
        paidBillsAdapter.data = paidBills
    }

    private fun startRazorpayPayment(bill: Bill,keyId:String,keySecret:String) {
        currentBill = bill
        try {
            val checkout = Checkout()
            checkout.setKeyID(keyId)

            val amount = (bill.amount.toDoubleOrNull() ?: 0.0) * 100
            val options = JSONObject().apply {
                put("name", "Livein Societies")
                put("description", "Payment for ${bill.type} bill - ${bill.month}")
                put("currency", "INR")
                put("amount", amount.toInt())

                // Remove transfers parameter as it's not supported in client-side SDK

                put("notes", JSONObject().apply {
                    put("society_id", societyId)
                    put("bill_type", billType)
                    put("month", bill.month)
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
            Log.d("Razorpay Start Failed", "Error: ${e.message}")
        }
    }

// Inside PayBillsActivity.kt, update the onPaymentSuccess method and add capturePayment method

    override fun onPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
        Log.d("PayBillsActivity", "Payment successful, Payment ID: $razorpayPaymentId")
        currentBill?.let { bill ->
            val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return
            val transactionDate = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
            val transactionTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())

            // Update bill payment status in your database first
            val updateMap = mapOf(
                "is_paid" to true,
                "transaction_id" to (razorpayPaymentId ?: "RZP${System.currentTimeMillis()}"),
                "transaction_date" to transactionDate,
                "transaction_time" to transactionTime,
                "society_id" to societyId,
                "payment_method" to "razorpay"
            )

            Log.d("PayBillsActivity", "Updating bill payment status in database...")
            viewModel.updateBillPayment(userId, bill.type, bill.month, updateMap) { result ->
                when (result) {
                    is Resource.Success -> {
                        Toast.makeText(this, "Payment Successful!", Toast.LENGTH_SHORT).show()
                        Log.d("PayBillsActivity", "Bill payment status updated successfully in DB.")

                        // First capture the payment, then do the transfer
                        if (!razorpayPaymentId.isNullOrEmpty()) {
                            Log.d("PayBillsActivity", "Capturing payment before transfer...")
                            capturePayment(
                                razorpayPaymentId,
                                (bill.amount.toDouble() * 100).toInt(),
                                bill
                            )
                        } else {
                            Log.e("PayBillsActivity", "Razorpay Payment ID is null or empty.")
                        }

                        // Refresh bills after successful payment
                        viewModel.fetchUnpaidBills(userId, billType)
                        viewModel.fetchPaidBills(userId, billType)
                    }

                    is Resource.Error -> {
                        Toast.makeText(this, "Failed to update payment status.", Toast.LENGTH_SHORT).show()
                        Log.e("PayBillsActivity", "Failed to update DB payment status: ${result.message}")
                    }

                    else -> Log.e("PayBillsActivity", "Unknown error while updating DB.")
                }
            }
        } ?: run {
            Log.e("PayBillsActivity", "Current Bill is null after payment success.")
        }
    }

    // Add this new method for capturing payments
    private fun capturePayment(paymentId: String, amountInPaise: Int, bill: Bill) {
        lifecycleScope.launch {
            try {
                Log.d("PayBillsActivity", "Attempting to capture payment: $paymentId")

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
                    Log.d("PayBillsActivity", "✅ Payment captured successfully!")

                    // Now that payment is captured, we can initiate the transfer
                    initiateTransferToSociety(paymentId, amountInPaise)
                } else {
                    val errorBody = response.errorBody()?.string()
                    Log.e("PayBillsActivity", "❌ Payment capture failed. Error: $errorBody")
                    Toast.makeText(this@PayBillsActivity, "Payment capture failed: $errorBody", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.e("PayBillsActivity", "Exception during payment capture: ${e.message}", e)
                Toast.makeText(this@PayBillsActivity, "Error capturing payment: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }


    private fun initiateTransferToSociety(paymentId: String, amountInPaise: Int) {
        lifecycleScope.launch {
            try {
                val accountId = SharedPrefManager.getString("societyAccountId")
                if (accountId.isEmpty()) {
                    Log.e("PayBillsActivity", "Society Account ID not found in SharedPreferences.")
                    return@launch
                }

                Log.d("PayBillsActivity", "Preparing transfer details...")
                val transferDetail = TransferDetail(
                    account = accountId,
                    amount = amountInPaise,
                    currency = "INR",
                    notes = mapOf(
                        "society_id" to societyId,
                        "user_id" to userId,
                        "bill_type" to billType
                    )
                )

                val transferRequest = TransferRequest(transfers = listOf(transferDetail))
                val authHeader = Credentials.basic(keyIdGlobal, keySecretGlobal)

                Log.d("PayBillsActivity", "Calling Razorpay API for transfer...")
                val response = RetrofitClient.razorpayApiService.createTransfer(
                    paymentId,
                    transferRequest,
                    authHeader
                )

                if (response.isSuccessful) {
                    Log.d("PayBillsActivity", "✅ Transfer successful! Response: ${response.body()}")
                } else {
                    val errorBody = response.errorBody()?.string()
                    Log.e("PayBillsActivity", "❌ Transfer failed. Error: $errorBody")
                }

            } catch (e: Exception) {
                Log.e("PayBillsActivity", "Exception during transfer: ${e.message}", e)
            }
        }
    }

    override fun onPaymentError(errorCode: Int, message: String?, paymentData: PaymentData?) {
        Log.d("Payment Failed", "$message")
        Toast.makeText(this, "Payment Failed: $message", Toast.LENGTH_LONG).show()
    }

    private fun getIconForType(type: String): Int {
        return when (type) {
            "rent" -> R.drawable.ic_bills
            "gas" -> R.drawable.ic_gas_bill
            "water" -> R.drawable.ic_water_bill
            "electricity" -> R.drawable.ic_electricity_bill
            "maintenance" -> R.drawable.ic_bills
            "waste_management" -> R.drawable.hugeicons_waste
            else -> R.drawable.ic_bills
        }
    }

    private fun checkIfNoData() {
        if (isTransactionsAvailable && isBillsAvailable) {
            binding.imageView7.visibility = View.GONE
            binding.textView11.visibility = View.GONE
            binding.textView8.visibility = View.VISIBLE
        } else {
            binding.imageView7.visibility = View.VISIBLE
            binding.textView11.visibility = View.VISIBLE
            binding.textView8.visibility = View.GONE
        }
    }

    private fun fetchSocietyAccountId(societyId: String) {
        Log.d("PayBillsActivity", "Fetching society account ID for society: $societyId")
        val databaseRef = FirebaseDatabase.getInstance().getReference("societies").child(societyId)

        databaseRef.child("account_id").get().addOnSuccessListener { snapshot ->
            if (snapshot.exists()) {
                val accountId = snapshot.getValue(String::class.java)
                if (!accountId.isNullOrEmpty()) {
                    SharedPrefManager.putString("societyAccountId", accountId)
                    Log.d("PayBillsActivity", "✅ Fetched and stored society account ID: $accountId")
                } else {
                    Log.e("PayBillsActivity", "❌ Account ID not found for society: $societyId")
                }
            } else {
                Log.e("PayBillsActivity", "❌ Snapshot doesn't exist for society: $societyId")
            }
        }.addOnFailureListener { exception ->
            Log.e("PayBillsActivity", "❌ Failed fetching society account ID: ${exception.message}")
        }
    }

    private fun fetchRazorpayCredentialsAndPay(bill: Bill) {
        lifecycleScope.launch {
            try {
                // 1. Fetch credentials using coroutines
                val snapshot = FirebaseDatabase.getInstance()
                    .getReference("super")
                    .get()
                    .await() // Suspends until result is available, no callbacks

                // 2. Extract the credentials
                if (snapshot.exists()) {
                    val keyId = snapshot.child("razorpay_key_id").getValue(String::class.java) ?: ""
                    val keySecret = snapshot.child("key_secret").getValue(String::class.java) ?: ""

                    keyIdGlobal = keyId
                    keySecretGlobal= keySecret
                    // 3. Start Razorpay payment with fetched credentials
                    startRazorpayPayment(bill,keyId, keySecret)
                } else {
                    Toast.makeText(this@PayBillsActivity,
                        "Payment configuration not found",
                        Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@PayBillsActivity,
                    "Error fetching payment configuration: ${e.message}",
                    Toast.LENGTH_SHORT).show()
            }
        }
    }
}
