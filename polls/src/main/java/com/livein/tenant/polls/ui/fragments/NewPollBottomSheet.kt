package com.livein.tenant.polls.ui.fragments

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.polls.R
import com.livein.tenant.polls.data.model.Poll
import com.livein.tenant.polls.data.model.PollOption
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID


class NewPollBottomSheet : BottomSheetDialogFragment() {

    private lateinit var societyId: String
    private lateinit var userId: String
    private lateinit var userName: String
    private lateinit var flatDetails: String

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {

        userId = FirebaseAuth.getInstance().currentUser?.uid!!
        societyId = SharedPrefManager.getString("societyId")
        userName = SharedPrefManager.getString("userName")
        flatDetails = SharedPrefManager.getString("flatDetails")

        return inflater.inflate(R.layout.bottom_sheet_new_poll, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val editTextPollTitle = view.findViewById<EditText>(R.id.editTextPollTitle)
        val editTextOption1 = view.findViewById<EditText>(R.id.editTextOption1)
        val editTextOption2 = view.findViewById<EditText>(R.id.editTextOption2)
        val editTextOption3 = view.findViewById<EditText>(R.id.editTextOption3)
        val editTextOption4 = view.findViewById<EditText>(R.id.editTextOption4)
        val editTextEndDate = view.findViewById<EditText>(R.id.editTextEndDate)
        val editTextEndTime = view.findViewById<EditText>(R.id.editTextEndTime)
        val btnConfirm = view.findViewById<Button>(R.id.btn_confirm)
        val btnCancel = view.findViewById<Button>(R.id.btn_cancel)

        // Date picker for End Date
        editTextEndDate.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                val calendar = Calendar.getInstance()
                DatePickerDialog(
                    requireContext(),
                    { _, year, month, dayOfMonth ->
                        editTextEndDate.setText(String.format("%02d/%02d/%04d", dayOfMonth, month + 1, year))
                    },
                    calendar.get(Calendar.YEAR),
                    calendar.get(Calendar.MONTH),
                    calendar.get(Calendar.DAY_OF_MONTH)
                ).show()
            }
        }

        // Time picker for End Time
        editTextEndTime.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                val calendar = Calendar.getInstance()
                TimePickerDialog(
                    requireContext(),
                    { _, hourOfDay, minute ->
                        editTextEndTime.setText(String.format("%02d:%02d", hourOfDay, minute))
                    },
                    calendar.get(Calendar.HOUR_OF_DAY),
                    calendar.get(Calendar.MINUTE),
                    true
                ).show()
            }
        }

        btnConfirm.setOnClickListener {
            val title = editTextPollTitle.text.toString().trim()
            val option1 = editTextOption1.text.toString().trim()
            val option2 = editTextOption2.text.toString().trim()
            val option3 = editTextOption3.text.toString().trim()
            val option4 = editTextOption4.text.toString().trim()
            val endDate = editTextEndDate.text.toString().trim()
            val endTime = editTextEndTime.text.toString().trim()

            // Validation
            if (title.isEmpty() || option1.isEmpty() || option2.isEmpty() ||
                option3.isEmpty() || option4.isEmpty() || endDate.isEmpty() || endTime.isEmpty()
            ) {
                Toast.makeText(requireContext(), "Please fill all fields", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Get current date and time for publishDate and publishTime
            val currentDate = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())
            val currentTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

            // Construct Poll object
            val poll = Poll(
                id = UUID.randomUUID().toString(),
                title = title,
                userName = userName, // Replace with actual user name
                userId = userId, // Replace with actual user ID
                publishDate = currentDate,
                publishTime = currentTime,
                endDate = endDate,
                endTime = endTime,
                options = mapOf(
                    "option_1" to PollOption(id = "option_1", text = option1),
                    "option_2" to PollOption(id = "option_2", text = option2),
                    "option_3" to PollOption(id = "option_3", text = option3),
                    "option_4" to PollOption(id = "option_4", text = option4)
                )
            )

            // Push to Firebase
            val databaseReference = FirebaseDatabase.getInstance().getReference("polls").child(societyId)
            databaseReference.child(poll.id).setValue(poll)
                .addOnSuccessListener {
                    Toast.makeText(requireContext(), "Poll created successfully", Toast.LENGTH_SHORT).show()
                    dismiss()
                }
                .addOnFailureListener { exception ->
                    Toast.makeText(requireContext(), "Failed to create poll: ${exception.message}", Toast.LENGTH_SHORT).show()
                }
        }

        btnCancel.setOnClickListener {
            dismiss()
        }
    }

    override fun onStart() {
        super.onStart()
        dialog?.setCancelable(false)
        dialog?.setCanceledOnTouchOutside(false)
    }
}

