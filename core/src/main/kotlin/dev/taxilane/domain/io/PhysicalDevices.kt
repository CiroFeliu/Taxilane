package dev.taxilane.domain.io

import dev.taxilane.domain.model.DeviceLeases
import dev.taxilane.domain.model.PhysicalDeviceListing
import dev.taxilane.domain.model.RecordedDevice

interface PhysicalDevices {

    suspend fun list(folders: List<String>, lastResort: List<String> = emptyList()): PhysicalDeviceListing
}

interface PhysicalDeviceInventoryStore {

    fun read(): List<RecordedDevice>

    fun write(devices: List<RecordedDevice>)
}

interface PhysicalDeviceLeaseStore {

    fun read(): DeviceLeases

    fun write(leases: DeviceLeases)
}
