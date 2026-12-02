package com.rudra.protector

import android.app.admin.DeviceAdminReceiver

/** Device Policy Controller receiver. Full kiosk controls require this app to be device owner. */
class RudraDeviceAdminReceiver : DeviceAdminReceiver()
