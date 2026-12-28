# Device acceptance checklist

Use only practice data. These checks are pending. Run on an API 26 device, on Android 12–13 and on a current target-SDK device, including at least one manufacturer with restrictive battery management. Record device, OS, permission state, scheduled instant, observed delivery instant and outcome.

- [ ] Install fresh, choose each language, check the largest font, TalkBack focus and button labels, dark mode, small display, tablet split view and rotation. Recreate the activity during editing.
- [ ] Deny and grant notifications, microphone, full-screen access and exact scheduling separately. Check app settings on permanent denial. Revoke exact access after arming and reopen. Verify the fallback delay warning.
- [ ] Use airplane mode throughout PDF import, verification, private photo selection, recording, playback, snooze, confirmations and report export. Select local files only.
- [ ] Try the practice PDF, a scan, repeated fields, an encrypted file, corrupt content, an oversized document and an extreme page ratio. Ensure no unverified reminders appear. Compare bounding boxes with the original at multiple zoom scales and after reopening.
- [ ] Schedule two profiles for the same minute. Check independent notification tags, labels, status changes and inventory. Verify that only one sound stream plays. Stop without confirming. Leave one reminder unanswered for 30 minutes and inspect recovery.
- [ ] Snooze 5, 10, 15 and custom minutes. Check original future occurrences and maximum repeat count. Confirm twice rapidly and correct the entry. Verify one deduction and one reversal.
- [ ] Set an interval crossing midnight and a fixed time across a DST change. Change timezone, adjust device clock, edit a schedule and archive a medicine. Check for stale alerts and preserved history.
- [ ] Test process eviction, reboot followed by unlock, shutdown across a reminder, force stop and relaunch. Check future alarms and missed summary. No delivery is possible during shutdown or force stop.
- [ ] Lock screen, enable the optional biometric gate, cancel authentication, then unlock with credentials. Verify that notification text, screenshots and recent-app previews reveal no patient details.
- [ ] Compare normal delivery, Doze, battery saver, restricted background use, silent notifications, zero alarm volume and Do Not Disturb. Check notification fallback when full-screen access is denied.
- [ ] Pause and resume recording, interrupt with another app, play a saved recording, delete the assigned file, simulate a corrupt file and verify standard alarm fallback. Check microphone and playback release.
- [ ] Export seven- and thirty-day reports, inspect non-Latin text, delete app data, reopen and confirm profiles, files and alarms are gone. Delete exported test reports separately.
