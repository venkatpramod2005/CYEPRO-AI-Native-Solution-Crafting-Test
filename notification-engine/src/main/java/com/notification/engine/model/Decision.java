package com.notification.engine.model;

/**
 * Enumeration of possible notification decisions.
 * NOW    → send immediately
 * LATER  → defer/schedule for future delivery
 * NEVER  → suppress entirely
 */
public enum Decision {
    NOW,
    LATER,
    NEVER
}
