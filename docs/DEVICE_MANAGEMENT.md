# Rudra managed-device and child-mode setup

## Security model

Rudra has two operating modes:

- **Standard phone mode:** child profiles are a convenience launcher only. Android does not let an ordinary app block navigation or prevent other apps from opening.
- **Managed-device mode:** the device must be provisioned with Rudra as Android Device Owner (a Device Policy Controller). This is the mode that can apply Android Lock Task Mode, restrict the lock-task app allowlist, and suspend apps after parent-configured daily usage limits.

Device Owner provisioning is an explicit Android Enterprise enrollment step. It is not granted by the normal Device Administrator prompt and generally must be completed during initial device setup or after a factory reset. Do not attempt it on a phone containing data that has not been backed up.

## QA enrollment only

On a clean test device with USB debugging enabled and before adding accounts, an authorized tester can use:

```sh
adb shell dpm set-device-owner com.rudra.protector/.RudraDeviceAdminReceiver
```

The command is for a dedicated test device. For production deployments, use Android Enterprise fully managed device provisioning (QR/NFC/zero-touch) and validate the provisioning payload for the target Android version and OEM.

## Unenrollment and factory-reset warning

Exiting Child Mode does not remove Rudra as Device Owner; it only ends the child session and restores packages suspended by Rudra. Android's `clearDeviceOwnerApp()` API is deprecated and documented as testing-only. Android recommends a factory reset rather than using that API to remove a Device Owner, because policy cleanup is best-effort. Do not enroll a personal phone unless the owner accepts the provisioning and unenrollment consequences. The production product should target dedicated or intentionally managed devices and provide clear pre-enrollment warnings.

## Parent recovery

1. Return from the approved app to Rudra's Child Mode screen.
2. Tap **Parent exit** and authenticate with the parent PIN.
3. Rudra removes the approved apps from the lock-task allowlist, stops lock task, and restores any packages it suspended for that profile.

When the parent PIN is first created, Rudra displays a one-time 12-digit recovery code. Store it offline. From the parent PIN prompt, choose **Forgot PIN?** or **Recovery code** to set a new PIN. A successful reset rotates the recovery code; the previous code stops working. If both PIN and recovery code are lost, use the documented device-owner removal/reprovisioning process for that device; factory reset may be required.

## Screen-time behavior

The parent must grant Android Usage Access in Settings. Rudra reads today's foreground-use totals on-device. A parent-set daily limit is enforced only when Rudra is Device Owner: once a package exceeds its limit, Rudra asks Android to suspend that package. The monitor checks about every 30 seconds while its foreground service remains running. Android may delay service execution or usage-stat updates, and suspension is not guaranteed to terminate an already-running foreground activity immediately. This is not a precision stopwatch.

## Required real-device QA

Test on Android 9, 12, 13, 14, 15 and 16 where available, plus at least one Samsung and one Motorola device:

- Provisioning success and failure, reboot, update, app reinstall, and device-owner status.
- Child launch, approved-app switching, Back behavior, Home/Recents/notification shade restrictions.
- Parent exit from every approved app and recovery after app crash.
- Usage Access grant/revoke, daily boundary reset, limit reached, app suspension, restore, and reboot.
- Emergency calling, accessibility services, keyboard, Wi-Fi setup, OS updates, and system dialogs.
- VPN DNS filtering interaction with managed mode.
- Verify no non-approved app can be launched from an approved app's share sheets, links, intents, or notifications.

Do not describe the standard mode as a device-wide child lock. Do not publish managed-mode claims until OEM and Android-version testing is complete.
