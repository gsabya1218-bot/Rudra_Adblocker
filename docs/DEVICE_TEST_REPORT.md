# Rudra physical-device test sheet

Complete this on a dedicated test phone only. Do not provision Device Owner on a personal phone unless you have backed it up and accept that removing Device Owner management may require a factory reset.

## Device details

- Manufacturer / model:
- Android version / security patch:
- Rudra version / commit:
- Device Owner enrolled: Yes / No
- Usage Access granted: Yes / No
- Test date:

## Test cases

| ID | Test | Expected result | Pass / Fail / Notes |
|---|---|---|---|
| STD-01 | Install without Device Owner enrollment | Family screen clearly says launcher-only; no kiosk claim | |
| PIN-01 | Create parent PIN | PIN accepted only at 6+ digits; one-time recovery code shown | |
| PIN-02 | Enter wrong PIN repeatedly | Temporary lockout appears after repeated failures | |
| PIN-03 | Recover using recovery code | PIN resets and a new recovery code replaces the old one | |
| PIN-04 | Reuse old recovery code | Rejected | |
| DPC-01 | Provision on clean test device | Android reports Rudra as Device Owner | |
| DPC-02 | Start Child Mode | Lock Task Mode starts; only Rudra and selected approved apps are permitted | |
| DPC-03 | Launch an approved app | App opens inside managed session | |
| DPC-04 | Launch a non-approved app through share sheet, deep link, notification, or intent | Android prevents opening it or keeps session restricted | |
| DPC-05 | Use Home, Recents, notification shade, system dialogs | Behavior matches configured Lock Task features; global power actions remain available | |
| EXIT-01 | Return from approved app and enter correct parent PIN | Lock Task ends and parent returns to Rudra | |
| EXIT-02 | Enter wrong PIN | Child session remains active | |
| EXIT-03 | Use recovery code to exit | PIN resets, new recovery code appears, child session ends | |
| TIME-01 | Revoke Usage Access | Rudra does not claim screen-time enforcement is active | |
| TIME-02 | Set a 1-minute daily limit | Usage report displays today's foreground time | |
| TIME-03 | Cross the configured limit | Rudra requests Android to suspend that approved app; verify it cannot be launched again | |
| TIME-04 | Cross midnight | Daily usage resets and Rudra restores packages it suspended when limits are no longer exceeded | |
| TIME-05 | Parent exits Child Mode | Apps suspended by that profile are restored | |
| REC-01 | Reboot while child session is active | Record whether Android returns to Rudra, the child app, or exits Lock Task; confirm parent can recover | |
| REC-02 | Force-stop or crash Rudra | Record behavior and verify no permanent navigation lock remains | |
| SYS-01 | Test emergency calling and power menu | Emergency access and normal device recovery remain usable | |
| SYS-02 | Test Wi-Fi, mobile data, keyboard, accessibility, OS update and another VPN | No system-critical function is blocked | |
| VPN-01 | Enable Rudra DNS filtering during managed session | DNS filtering and approved app launching work together; document conflicts | |
| UNENROLL-01 | Review Device Owner removal path | Parent understands whether factory reset is required before enrollment | |

## Evidence to capture

- Screenshot of Device Owner status (hide personal identifiers).
- Screenshot of Usage Access state.
- Screenshots of parent controls, approved apps and configured limits.
- Screen recording of approved-app launch, parent exit and recovery-code reset.
- Relevant Android version and model; do not share PINs or recovery codes.

## Sign-off

Do not mark the product as real-device tested until the critical cases pass on each supported OEM / Android version. A successful CI build is not a substitute for this test.
