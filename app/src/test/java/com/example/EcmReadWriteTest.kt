package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.model.ConnectedHardwareDevice
import com.example.model.DeviceConnectionType
import com.example.model.EcmOperationMode
import com.example.model.EcuFamily
import com.example.ui.components.DevicesDialog
import com.example.ui.components.ReadWriteDialog
import com.example.ui.components.WriteConfirmationDialog
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EcmReadWriteTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `ReadWriteDialog exposes Read ECM and Write ECM launch actions`() {
    var readEcmClicked = false
    var writeEcmClicked = false

    composeTestRule.setContent {
      MyApplicationTheme {
        ReadWriteDialog(
          fileName = "test.bin",
          data = ByteArray(1024),
          selectedOffset = 0,
          isModified = false,
          onWriteBytesAtOffset = { _, _, _ -> },
          onInjectFileAtOffset = {},
          onExportRangeToBin = { _, _, _ -> },
          onOpenFullFile = {},
          onSaveFullFile = {},
          onOpenHardwareDevices = {},
          onOpenEcmRead = { readEcmClicked = true },
          onOpenEcmWrite = { writeEcmClicked = true },
          onJumpToOffset = {},
          onCopyText = {},
          onDismiss = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("dialog_read_write").assertIsDisplayed()
    composeTestRule.onNodeWithTag("button_rw_read_ecm").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("button_rw_write_ecm").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertTrue("Expected Read ECM button callback to fire", readEcmClicked)
    assertTrue("Expected Write ECM button callback to fire", writeEcmClicked)
  }

  @Test
  fun `DevicesDialog switches between Read ECM and Write ECM modes and selects controller profile`() {
    composeTestRule.setContent {
      MyApplicationTheme {
        DevicesDialog(
          currentBinaryData = ByteArray(1024),
          ecuFamily = EcuFamily.GENERIC,
          initialOperationMode = EcmOperationMode.READ_ECM,
          onBinaryReadFromDevice = { _, _ -> },
          onDismiss = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("devices_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("button_read_from_device").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("ecm_profile_gm_ls1_p01").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("ecm_mode_write").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("ecm_seed_key_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("button_write_to_device").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `WriteConfirmationDialog displays ECM Flash Write verification gate`() {
    val dev = ConnectedHardwareDevice(
      id = "usb_obdx",
      name = "OBDX Pro VT",
      type = DeviceConnectionType.USB,
      addressOrPath = "USB0",
      isPhysicalLiveDevice = true,
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        WriteConfirmationDialog(
          targetDevice = dev,
          binaryData = ByteArray(512),
          startAddress = 0x4000,
          ecuFamily = EcuFamily.GM_DELCO_LS1_E38,
          onAutoFixChecksums = {},
          onConfirmFlash = {},
          onDismiss = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("write_confirmation_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithText("Confirm ECM Flash Write").assertIsDisplayed()
    composeTestRule.onNodeWithText("Verify & Write ECM").assertIsDisplayed()
  }
}
