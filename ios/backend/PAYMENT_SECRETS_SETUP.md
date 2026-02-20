# Razorpay secrets – one-time IAM step

The secrets **RAZORPAY_KEY_ID** and **RAZORPAY_KEY_SECRET** are already set in Firebase/Secret Manager.  
Deploy failed because the Cloud Functions service account needs permission to **read** them.

## Do this once (Google Cloud Console)

1. Open **Google Cloud Console** → [Secret Manager](https://console.cloud.google.com/security/secret-manager?project=live-in-project-dc7bd).
2. Select project **live-in-project-dc7bd**.
3. For **RAZORPAY_KEY_ID**:
   - Click the name → **Permissions** tab → **Grant access**.
   - **Principal:** `626948946882-compute@developer.gserviceaccount.com`
   - **Role:** **Secret Manager Secret Accessor**
   - Save.
4. Repeat for **RAZORPAY_KEY_SECRET** (same principal and role).

## Then deploy

```bash
cd "Live  in/Livein_User"
firebase deploy --only functions --project live-in-project-dc7bd
```

After this, payment callables (createRazorpayOrderV2, verifyRazorpayPaymentV2, verifyInstantFoodPayment) will use the Razorpay keys and the "Razorpay is not configured" / internal error should stop.
