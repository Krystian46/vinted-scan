# Vinted Scan for Zebra PS20

Created by Krystian Jucha.

> Unofficial companion app for people selling on Vinted. Not affiliated with, endorsed by, or connected to Vinted.

Android app for a Zebra PS20. Scan a barcode, then save the product name, the Vinted sale price in euros, and a **Sent** or **Not sent** status.

The status is chosen only by you. The app never sets or changes it automatically. New items start as **Not sent** unless you pick **Sent**.

## What it does

- Scan with the PS20 imager through DataWedge intent output or keyboard wedge input
- Manual barcode entry if the scanner is not configured
- Save barcode, product name, euro price, and status
- Show a saved item when the same barcode is scanned again, with edit, delete, and status controls
- List every saved item, search by barcode, name, or price, and filter by Sent / Not sent
- Keep data on the device across restarts
- Optional CSV export
- Scan a shipping label (bordereau d'envoi) and open live web tracking
- Attach a tracking number and carrier to a saved item without changing Sent / Not sent
- Record a purchase price (0 or blank if the item was free) and see sale, cost, and net profit
- Open Stats for earnings, expenses, net profit, item counts, and optional extra expenses
- See a 5-business-day shipping countdown on items that are still Not sent

## Requirements

- Zebra PS20 on Android 8.1 (API 27) or newer. This build also installs on Android 11 (API 30).
- Sideloading allowed on the device

## Install the APK

1. Copy `vinted-scan-ps20-v4.apk` to the PS20, or use USB debugging. Install it over v2 or v3; saved items are kept.
2. On the PS20, open the file and allow installs from that source if asked.
3. With USB debugging:

```bash
adb install -r vinted-scan-ps20-v4.apk
```

The sideload APK is zipaligned and signed with APK Signature Schemes v1, v2, and v3. `resources.arsc` is stored uncompressed and 4-byte aligned for Android 11.

## Shipping label tracking

Install v3 over v2. Saved items stay on the device.

1. Open a saved item and tap **Track**. You can scan the shipping label to attach it, or track the item barcode if that barcode is the label.
2. Or open the **Track** tab / **Scan shipping label** and scan any bordereau d'envoi. Tracking opens immediately. You can link the label to a saved item afterwards.
3. The tracking screen loads the detected carrier page in the app. Use the chips to switch to ParcelsApp, 17TRACK, or another carrier. **Open in browser** is available if a page does not load well in the WebView.
4. Attaching or checking a label never changes **Sent** / **Not sent**. Only you change that status.

CSV export includes `tracking_number`, `carrier`, `purchase_price`, `net_profit`, and `ship_by_date`.

## Cost, profit, and shipping deadline

Install v4 over v3. Saved items stay on the device. Existing items get purchase price €0.00 and a ship-by date five business days after they were saved.

1. When adding or editing an item, enter **Purchase price (€)**. `0`, `0.00`, or a blank field is saved as €0.00.
2. The item card and Saved list show Sale, Cost, and Net.
3. **Stats** shows Earnings, Expenses (item costs plus extra expenses), and Net profit. Filter by All time, This month, or This week. Use **Add expense** for packaging or other costs.
4. Not sent items show a shipping countdown. Sent items hide the countdown. Only you change Sent / Not sent.

## DataWedge setup

The app works without a custom profile. Default DataWedge keyboard output types the barcode and Enter.

Optional intent profile:

1. Open **DataWedge**.
2. Create a profile named `VintedScan`, or use the profile the app tries to create on launch.
3. Associate the profile with **Vinted Scan** (`be.krystian.salescan`).
4. Enable **Barcode input**.
5. Enable **Intent output**.
6. Intent action: `be.krystian.salescan.SCAN`
7. Intent category: `android.intent.category.DEFAULT`
8. Intent delivery: **Broadcast intent**
9. Keystroke output can stay enabled. Duplicate scans are ignored.

On launch, the app asks DataWedge to create this profile. If that does not happen, set it up by hand.

## Build

```bash
./gradlew testDebugUnitTest assembleRelease
./scripts/package-sideload-apk.sh
```

Sideload APK: `app/build/outputs/apk/release/vinted-scan-ps20-v4.apk`

## Limitations

- Verified with unit tests and Robolectric, not on a physical PS20
- Camera scanning is not included; the PS20 imager is used through DataWedge
- Data is stored only on the device

## Source archive

This source tree does not include the sideload keystore or signing passwords. To rebuild a signed APK, create your own keystore and set `VINTED_SCAN_STORE_PASSWORD` and `VINTED_SCAN_KEY_PASSWORD`. Without a keystore, `./gradlew assembleRelease` still builds an unsigned APK (this is how F-Droid builds it).
