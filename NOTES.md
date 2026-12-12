# Notes

<!--
## YYYY-MM-DD — <goal>
- Done:
- Failed / why:
- Next step:
- Verify: ./gradlew test
-->

## 2026-12-12 — RENPHO ES-CS20M BLE port
- Goal: scale not appearing in scan and not reading data.
- Done: scan no longer drops devices whose `BluetoothDevice.name` is null (use advertised name, show unnamed devices, likely-scale hint); added `neverForLocation` to BLUETOOTH_SCAN; rewrote `RenphoProtocol` to openScale's real ES-CS20M frames (55 AA cmd 00 len payload sum, u16be weight, 0x96/0x97/0x90/0x99 commands, 0xAD/0xAF fragment reassembly); manager now runs the 0x97→0x17→0x96→0x16→0x90 handshake with a serialized write queue, handles 0x14/0x18/0x19/0x11, and only persists final readings.
- Failed / why: not yet verified on the physical scale; the old parser/tests described an invented frame layout.
- Next step: install on device, scan and weigh; if no frames, capture logcat for BLE and compare against openScale `ESCS20MHandler`.
- Verify: ./gradlew test

## 2026-12-12 — Automatic app-open scale capture
- Goal: open the app, step on the scale, have the reading saved and the entry opened with no manual pairing step.
- Done: manager re-arms a passive `autoConnect` link to the remembered MAC; `ScaleSessionViewModel` (app-scoped) starts listening on RESUMED main tabs, silently saves final readings as RENPHO, and navigates to the saved entry for editing. Removed persistence from `BleViewModel` (single writer). Edit now preserves `MeasurementSource`.
- Failed / why: not yet verified on hardware; relies on Samsung delivering a pending `autoConnect` while foregrounded.
- Next step: open app on device, step on scale, confirm entry opens saved; watch for reconnect loops after a reading.
- Verify: ./gradlew test
