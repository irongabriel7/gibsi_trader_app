# Firebase Service Account Setup Guide

## Issue
The backend is returning 400 Bad Request when registering FCM tokens because it's missing the Firebase service account JSON file.

## Solution

### Step 1: Create Firebase Service Account
1. Go to [Firebase Console](https://console.firebase.google.com/)
2. Select your project: `gibsi-6de19`
3. Go to Project Settings (gear icon)
4. Go to "Service accounts" tab
5. Click "Generate new private key"
6. Download the JSON file

### Step 2: Place the Service Account File
The backend code expects the file at: `../gibsi-6de19-firebase-adminsdk-fbsvc-5929d07e4f.json`

You need to place this file in the correct location relative to your backend server.

### Step 3: Update Backend Environment
Make sure your backend has the correct environment variable:
```bash
export FIREBASE_SERVICE_ACCOUNT="../gibsi-6de19-firebase-adminsdk-fbsvc-5929d07e4f.json"
```

### Step 4: Verify Backend Configuration
The backend should now be able to:
1. Initialize Firebase Admin SDK
2. Accept FCM token registrations
3. Send push notifications

## Testing
After setting up the service account:
1. Run the Android app
2. Check logs for "FCM token uploaded successfully"
3. Test sending a notification from your backend

## Troubleshooting
- If you still get 400 errors, check the backend logs for specific error messages
- Ensure the service account JSON file has the correct permissions
- Verify the file path in your backend environment variables

