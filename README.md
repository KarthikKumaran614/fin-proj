# UPI Split Now, Pay Later

## Getting Started

1. Open Android Studio.
2. Select **Open** and choose the `d:/ProjFinTech/UPI_Split_App` folder.
3. Android Studio will detect the Gradle files and start syncing.
   - If it effectively asks to upgrade Gradle wrapper, say **Yes**.
4. Once synced, select the `app` configuration and press **Run**.

## Features

- **Login**: Simple Name/Phone entry.
- **Create Bill**: Add friends and split amount.
- **Pay/Split**:
    - **Mark Paid**: Manually track who paid.
    - **Share**: Sends a WhatsApp/SMS intent with a UPI deep link (`upi://pay`).
    - **Pay (Self)**: Opens the system UPI payment sheet.

## Design
- Built with **Jetpack Compose**.
- Dark Mode / Modern UI style.
