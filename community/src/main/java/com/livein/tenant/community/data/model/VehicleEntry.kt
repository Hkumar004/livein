package com.livein.tenant.community.data.model

data class VehicleEntry(
    val driverContact: String = "",
    val driverName: String = "",
    val entryDate: String = "",
    val entryGate: String = "",
    val entryTime: String = "",
    val vehicleNoPlate: String = "",
    val vehicleType: String = "",
    val status: String = "",
    val id: String = "" // Firebase key
) {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this("","","", "","","","","","")
}



