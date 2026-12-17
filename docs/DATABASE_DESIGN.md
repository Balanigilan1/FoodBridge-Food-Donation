# Suggested MySQL data model

## users
`id`, `full_name`, `email` (unique), `password_hash`, `age`, `phone`, `address`, `latitude`, `longitude`, `email_verified`, `account_status`, `deactivation_requested_at`, `deactivation_at`, `created_at`, `updated_at`.

## verification_tokens
`id`, `user_id`, `token_hash`, `purpose` (`REGISTRATION` or `HANDOVER`), `expires_at`, `attempt_count`, `used_at`, `created_at`. Store hashes only.

## password_reset_tokens
`id`, `user_id`, `token_hash`, `expires_at`, `used_at`, `created_at`. Store SHA-256 hash only; 15-minute expiry.

## donations
`id`, `donor_id`, `title`, `category`, `description`, `quantity`, `unit`, `expiry_at`, `pickup_address`, `latitude`, `longitude`, `donor_radius_km`, `status` (`AVAILABLE`, `RESERVED`, `COMPLETED`, `UNAVAILABLE`, `EXPIRED`), `reserved_by_request_id`, `created_at`, `updated_at`.

## donation_images
`id`, `donation_id`, `object_key`, `content_type`, `created_at`. Enforce max ten images in service validation.

## food_requests
`id`, `donation_id`, `receiver_id`, `status` (`PENDING`, `ACCEPTED`, `REJECTED`, `CANCELLED`, `COMPLETED`), `message`, `accepted_at`, `completed_at`, `created_at`, `updated_at`. Ensure only one active accepted reservation per donation with transaction/locking and database constraint strategy.

## notifications
`id`, `user_id`, `type`, `message`, `read_at`, `created_at`.

## audit_events
`id`, `actor_user_id`, `entity_type`, `entity_id`, `action`, `created_at`. Never store secrets or OTP values.

Use indexes on users.email, donations.status/expiry, donations donor coordinates as appropriate, food_requests donation/status and receiver/status. For high-volume geospatial search, consider MySQL spatial columns and spatial indexes after the first working version.
