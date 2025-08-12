package com.livein.tenant.bookings.ui.fragments

import android.os.Parcel
import android.os.Parcelable
import com.google.android.material.datepicker.CalendarConstraints

class DateValidatorExcluding(
    private val unavailableDates: Set<Long>,
    private val minDateEpochDay: Long
) : CalendarConstraints.DateValidator {

    override fun isValid(date: Long): Boolean {
        val epochDay = date / (24 * 60 * 60 * 1000) // Convert timestamp to epoch days
        return epochDay >= minDateEpochDay && epochDay !in unavailableDates
    }

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeLongArray(unavailableDates.toLongArray())
        dest.writeLong(minDateEpochDay)
    }

    override fun describeContents(): Int = 0

    companion object CREATOR : Parcelable.Creator<DateValidatorExcluding> {
        override fun createFromParcel(parcel: Parcel): DateValidatorExcluding {
            val unavailableDates = parcel.createLongArray()?.toSet() ?: emptySet()
            val minDateEpochDay = parcel.readLong()
            return DateValidatorExcluding(unavailableDates, minDateEpochDay)
        }

        override fun newArray(size: Int): Array<DateValidatorExcluding?> = arrayOfNulls(size)
    }
}
