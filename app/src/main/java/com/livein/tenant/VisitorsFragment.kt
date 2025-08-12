package com.livein.tenant

import android.app.Dialog
import android.app.TimePickerDialog
import android.content.res.Resources
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.livein.tenant.databinding.FragmentVisitorsBinding
import com.livein.tenant.models.Visitor
import com.livein.tenant.core.utils.SharedPrefManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import java.util.Calendar


class VisitorsFragment : Fragment() {


    private lateinit var binding: FragmentVisitorsBinding

    private lateinit var societyId: String
    private lateinit var userId: String
    private lateinit var userName: String
    private lateinit var flatDetails: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentVisitorsBinding.inflate(inflater, container, false)

        userId = FirebaseAuth.getInstance().currentUser?.uid!!
        societyId = SharedPrefManager.getString("societyId")
        userName = SharedPrefManager.getString("userName")
        flatDetails = SharedPrefManager.getString("flatDetails")

        fetchVisitors()

        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)


        binding.apply {

            view.findViewById<ImageView>(R.id.img_back_visitors).setOnClickListener {

                requireActivity().onBackPressedDispatcher.onBackPressed()

            }

            fabNewVisitor.setOnClickListener {

                showVisitorDialog()

            }
        }
    }

    private fun showVisitorDialog() {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_new_visitor)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        val windowParams = dialog.window?.attributes
        val margin = 50
        windowParams?.width = ViewGroup.LayoutParams.MATCH_PARENT
        dialog.window?.setLayout(
            Resources.getSystem().displayMetrics.widthPixels - (2 * margin),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        // Initialize the input fields and buttons
        val nameEditText = dialog.findViewById<EditText>(R.id.visitorNameInfo)
        val relationEditText = dialog.findViewById<EditText>(R.id.textvisitorRelation)
        val timeEditText = dialog.findViewById<EditText>(R.id.textVisitorTime)

        val btnConfirm = dialog.findViewById<Button>(R.id.btn_confirm)
        val btnCancel = dialog.findViewById<Button>(R.id.btn_cancel)

        // Set TimePicker for Visit Time
        timeEditText.setOnClickListener {
            val calendar = Calendar.getInstance()
            val hour = calendar.get(Calendar.HOUR_OF_DAY)
            val minute = calendar.get(Calendar.MINUTE)

            TimePickerDialog(
                requireContext(),
                { _, selectedHour, selectedMinute ->
                    val formattedTime = String.format("%02d:%02d %s",
                        if (selectedHour > 12) selectedHour - 12 else selectedHour,
                        selectedMinute,
                        if (selectedHour >= 12) "PM" else "AM"
                    )
                    timeEditText.setText(formattedTime)
                },
                hour,
                minute,
                false
            ).show()
        }

        btnConfirm.setOnClickListener {
            val name = nameEditText.text.toString().trim()
            val relation = relationEditText.text.toString().trim()
            val visitTime = timeEditText.text.toString().trim()
            val visitDate = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())
            val status = "Not arrived"
            val generatedCode = (100000..999999).random().toString()

            if (name.isEmpty() || relation.isEmpty() || visitTime.isEmpty()) {
                Toast.makeText(requireContext(), "All fields are required", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Create a new visitor entry
            val visitorData = mapOf(
                "name" to name,
                "relation" to relation,
                "flatDetails" to flatDetails,
                "visitTime" to visitTime,
                "visitDate" to visitDate,
                "status" to status,
                "generatedCode" to generatedCode
            )

            // Add to Firebase
            val visitorsRef = FirebaseDatabase.getInstance().getReference("visitors").child(societyId).child(userId)
            val newVisitorId = visitorsRef.push().key
            if (newVisitorId != null) {
                visitorsRef.child(newVisitorId).setValue(visitorData)
                    .addOnSuccessListener {
                        Toast.makeText(requireContext(), "Visitor added successfully", Toast.LENGTH_SHORT).show()
                        dialog.dismiss()
                    }
                    .addOnFailureListener {
                        Toast.makeText(requireContext(), "Failed to add visitor", Toast.LENGTH_SHORT).show()
                    }
            }
        }

        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }




    private fun fetchVisitors() {

        val databaseReference = FirebaseDatabase.getInstance().getReference("visitors").child(societyId).child(userId)
        databaseReference.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val visitors = mutableListOf<Visitor>()
                snapshot.children.forEach { data ->
                    data.getValue(Visitor::class.java)?.let { visitor ->
                        val visitorId = data.key ?: ""
                        visitors.add(visitor.copy(id = visitorId))

                    }
                }

                if (visitors.isEmpty()){
                    binding.imageView7.visibility = View.VISIBLE
                    binding.textView11.visibility = View.VISIBLE
                }else {

                    setupVisitorsRecyclerView(visitors)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(context, "Failed to load events: ${error.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun setupVisitorsRecyclerView(visiors: List<Visitor>) {
        val recyclerView = view?.findViewById<RecyclerView>(com.livein.tenant.R.id.rv_visitors)
        recyclerView?.layoutManager = LinearLayoutManager(requireContext())

        // Explicitly specify the generic type for GenericAdapter
        val adapter: GenericAdapter<Visitor> = GenericAdapter(
            context = requireContext(),
            layoutResId = R.layout.item_rv_visitor,
            onBind = { view, visitor, _ ->
                val textVisitorName = view.findViewById<TextView>(R.id.text_visitor_name_relation)
                val textVisitorDateTime = view.findViewById<TextView>(R.id.text_visitor_datetime)
                val textVisitorStatus = view.findViewById<TextView>(R.id.text_visitor_status)
                val textVisitorCode = view.findViewById<TextView>(R.id.text_visitor_code)


                // Bind data
                textVisitorName.text = visitor.name
                textVisitorDateTime.text = "${visitor.visitDate} - ${visitor.visitTime}"
                textVisitorStatus.text = visitor.status
                textVisitorCode.text = visitor.generatedCode


            },
            onItemClick = { position ->


            }
        )

        // Set the adapter to the RecyclerView
        recyclerView?.adapter = adapter
        // Assign the list to the adapter's data property
        adapter.data = visiors
    }

    companion object {
        private const val TAG = "VisitorsFragment"
        fun newInstance(): VisitorsFragment = VisitorsFragment()
    }
}