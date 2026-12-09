package com.example.model

import kotlinx.coroutines.flow.Flow

enum class DeviceConnectionType {
  USB,
  BLUETOOTH,
  J2534_PASSTHRU,
  COM_SERIAL,
}

data class ConnectedHardwareDevice(
  val id: String,
  val name: String,
  val type: DeviceConnectionType,
  val addressOrPath: String,
  val vendorId: Int? = null,
  val productId: Int? = null,
  val protocol: String = "CAN 500kbps (ISO 15765-4)",
  val isEfiLiveOrHptDongle: Boolean = false,
  val supportsVpw4x: Boolean = false,
  val maxBlockBytes: Int = 512,
  val isPhysicalLiveDevice: Boolean = false,
  val dllLibraryPath: String = "",
  val requires32BitBridgeWorker: Boolean = false,
)

data class FlashProgress(
  val progressPercent: Float,
  val currentAddress: Int,
  val totalBytes: Int,
  val statusText: String,
  val isComplete: Boolean = false,
  val isError: Boolean = false,
  val crc32VerifiedHex: String? = null,
)

data class ObdxAutoConnectResult(
  val foundDevices: List<ConnectedHardwareDevice> = emptyList(),
  val connectedDevice: ConnectedHardwareDevice? = null,
  val firmwareBanner: String = "",
  val isLiveConnected: Boolean = false,
  val statusMessage: String = "",
  val isError: Boolean = false,
)

interface HardwareTransport {
  suspend fun enumerateAllDevices(): List<ConnectedHardwareDevice>
  fun discoverBluetoothDevicesFlow(timeoutMs: Long = 10_000L): Flow<List<ConnectedHardwareDevice>>
  fun readBinaryStream(
    device: ConnectedHardwareDevice,
    totalBytes: Int = 1024,
    startAddress: Int = 0x0000,
    enableVpw4x: Boolean = true,
    ecmProfile: EcmTargetProfile = EcmTargetProfile.AUTO_UDS,
  ): Flow<Pair<FlashProgress, ByteArray?>>

  fun writeBinaryStream(
    device: ConnectedHardwareDevice,
    binaryData: ByteArray,
    startAddress: Int = 0x0000,
    verifyAfterWrite: Boolean = true,
    enableVpw4x: Boolean = true,
    maxBlockSize: Int = 4096,
    ecmProfile: EcmTargetProfile = EcmTargetProfile.AUTO_UDS,
  ): Flow<FlashProgress>
}
