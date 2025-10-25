# Backend Changes Required

# 1. Update the register endpoint to handle authenticated token registration
@notifier.route("/api/register", methods=["POST"])
def register_token():
    data = request.get_json(force=True) or {}
    token = data.get("token")
    gid = data.get("gid")
    
    # Get authorization header
    auth_header = request.headers.get('Authorization')
    if not auth_header or not auth_header.startswith('Bearer '):
        return jsonify({"error": "Authorization token required"}), 401
    
    access_token = auth_header.split(' ')[1]
    
    # Verify the access token and get user
    try:
        user_gid = decode_token(access_token)  # Your JWT decode function
        if str(user_gid) != str(gid):
            return jsonify({"error": "Invalid user"}), 403
    except Exception as e:
        return jsonify({"error": "Invalid token"}), 401
    
    if not token:
        return jsonify({"error": "token required"}), 400
    
    # Update user collection with device token
    user_collection = db["user"]
    result = user_collection.update_one(
        {"gid": int(gid)}, 
        {"$set": {"device_token": token}}
    )
    
    if result.matched_count == 0:
        return jsonify({"error": "User not found"}), 404
    
    return jsonify({"message": "Token registered successfully"}), 200

# 2. Update user collection schema to include device_token field
# Sample user document structure:
"""
{
    "gid": 3,
    "username": "gabriel",
    "email": "irongabriel7@gmail.com",
    "password_hash": "scrypt:32768:8:1$E8tPSEMmbVcjri1F$c4801f734b946d640ca4698a9e34096743c2…",
    "passcode_hash": "scrypt:32768:8:1$uYDxGTSQEeKwcY3K$6eff1b45fd233ca2c23f6a8ba31042c364d5…",
    "created_at": "2025-08-10T16:28:07.210+00:00",
    "last_login": "2025-08-30T19:10:20.356+00:00",
    "Active": true,
    "logged_in": false,
    "usertype": "admin",
    "last_active": "2025-08-30T19:24:55.735+00:00",
    "device_token": "fcm_token_here"  # New field for FCM token
}
"""

# 3. Update notification sending logic to use device_token from user collection
def send_notification_to_user(gid, title, message):
    user = db["user"].find_one({"gid": gid})
    if user and user.get("device_token"):
        # Send FCM notification using the device_token
        send_fcm_notification(user["device_token"], title, message)
    else:
        print(f"No device token found for user {gid}")

# 4. Remove the old tokens collection usage
# The old tokens collection is no longer needed since device tokens are stored in user collection







