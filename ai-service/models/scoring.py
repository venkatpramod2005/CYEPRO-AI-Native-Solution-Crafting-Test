"""
Scoring and similarity logic for the AI/ML service.

Uses heuristic/mock ML approaches for the prototype:
- Priority scoring: keyword-based heuristic with weighted factors
- Similarity detection: character n-gram Jaccard similarity + token overlap

In production, these would be replaced with trained ML models
(e.g., a fine-tuned classifier for scoring, sentence-transformers for similarity).
"""

import re
import math
from collections import Counter


# ─── Priority Scoring ───────────────────────────────────────────────

# Keyword weights for event type classification
EVENT_TYPE_WEIGHTS = {
    "critical": 0.95,
    "emergency": 0.95,
    "security": 0.85,
    "alert": 0.80,
    "warning": 0.65,
    "update": 0.50,
    "reminder": 0.45,
    "info": 0.35,
    "digest": 0.30,
    "promotion": 0.20,
    "marketing": 0.15,
    "offer": 0.20,
}

# Channel urgency scores
CHANNEL_WEIGHTS = {
    "push": 0.15,
    "sms": 0.10,
    "email": 0.05,
    "in-app": 0.00,
}

# Message urgency keywords
URGENT_KEYWORDS = [
    "urgent", "immediately", "critical", "emergency", "alert",
    "breach", "failure", "down", "outage", "security", "compromised",
    "unauthorized", "expired", "deadline", "overdue"
]

LOW_PRIORITY_KEYWORDS = [
    "weekly", "digest", "newsletter", "sale", "discount", "offer",
    "subscribe", "unsubscribe", "preferences", "settings"
]


def compute_priority_score(
    event_type: str,
    message: str,
    source: str,
    channel: str,
    priority_hint: str = None
) -> tuple[float, float, dict]:
    """
    Compute a priority score for a notification event.

    Returns:
        tuple of (score, confidence, factors_dict)
        - score: float between 0.0 and 1.0
        - confidence: model confidence (0.0–1.0)
        - factors: breakdown of what influenced the score
    """
    factors = {}
    score = 0.5  # base score

    # Factor 1: Event type keyword matching
    type_lower = event_type.lower() if event_type else ""
    type_score = 0.0
    for keyword, weight in EVENT_TYPE_WEIGHTS.items():
        if keyword in type_lower:
            type_score = max(type_score, weight)
    if type_score > 0:
        score = type_score
        factors["event_type"] = f"{type_lower} → base score {type_score:.2f}"
    else:
        factors["event_type"] = f"{type_lower} → default base 0.50"

    # Factor 2: Channel urgency
    channel_lower = channel.lower() if channel else ""
    channel_adj = CHANNEL_WEIGHTS.get(channel_lower, 0.0)
    score += channel_adj
    factors["channel"] = f"{channel_lower} → adjustment {channel_adj:+.2f}"

    # Factor 3: Message content analysis
    msg_lower = message.lower() if message else ""
    urgent_count = sum(1 for kw in URGENT_KEYWORDS if kw in msg_lower)
    low_count = sum(1 for kw in LOW_PRIORITY_KEYWORDS if kw in msg_lower)

    msg_adjustment = (urgent_count * 0.05) - (low_count * 0.04)
    score += msg_adjustment
    factors["message_keywords"] = (
        f"{urgent_count} urgent, {low_count} low-priority → adjustment {msg_adjustment:+.2f}"
    )

    # Factor 4: Message length (very long messages tend to be lower priority)
    msg_len = len(message) if message else 0
    if msg_len > 500:
        length_penalty = -0.05
    elif msg_len < 50:
        length_penalty = 0.02  # short = likely urgent
    else:
        length_penalty = 0.0
    score += length_penalty
    factors["message_length"] = f"{msg_len} chars → adjustment {length_penalty:+.2f}"

    # Factor 5: Priority hint
    if priority_hint:
        hint_map = {
            "critical": 0.20,
            "high": 0.10,
            "medium": 0.00,
            "low": -0.10,
        }
        hint_adj = hint_map.get(priority_hint.lower(), 0.0)
        score += hint_adj
        factors["priority_hint"] = f"{priority_hint} → adjustment {hint_adj:+.2f}"

    # Clamp score to [0.0, 1.0]
    score = max(0.0, min(1.0, score))

    # Confidence: higher when more factors are decisive
    confidence = min(1.0, 0.6 + (urgent_count * 0.1) + (0.1 if type_score > 0 else 0))

    return score, confidence, factors


# ─── Similarity Detection ───────────────────────────────────────────

def compute_similarity(message1: str, message2: str) -> tuple[float, str]:
    """
    Compute text similarity between two messages using a combination of:
    1. Token overlap (Jaccard similarity on word sets)
    2. Character n-gram similarity (trigram Jaccard)
    3. Normalized edit distance ratio

    Returns:
        tuple of (similarity_score, method_name)
    """
    if not message1 or not message2:
        return 0.0, "empty_input"

    # Normalize text
    m1 = _normalize(message1)
    m2 = _normalize(message2)

    # Exact match
    if m1 == m2:
        return 1.0, "exact_match"

    # Method 1: Token Jaccard similarity
    tokens1 = set(m1.split())
    tokens2 = set(m2.split())
    if tokens1 and tokens2:
        token_jaccard = len(tokens1 & tokens2) / len(tokens1 | tokens2)
    else:
        token_jaccard = 0.0

    # Method 2: Character trigram Jaccard
    trigrams1 = _get_ngrams(m1, 3)
    trigrams2 = _get_ngrams(m2, 3)
    if trigrams1 and trigrams2:
        trigram_jaccard = len(trigrams1 & trigrams2) / len(trigrams1 | trigrams2)
    else:
        trigram_jaccard = 0.0

    # Method 3: Length-normalized token overlap
    tokens1_multi = Counter(m1.split())
    tokens2_multi = Counter(m2.split())
    overlap = sum((tokens1_multi & tokens2_multi).values())
    total = max(sum(tokens1_multi.values()), sum(tokens2_multi.values()))
    token_overlap = overlap / total if total > 0 else 0.0

    # Weighted combination
    similarity = (
        0.35 * token_jaccard +
        0.40 * trigram_jaccard +
        0.25 * token_overlap
    )

    return round(min(1.0, similarity), 4), "combined_jaccard_ngram"


def _normalize(text: str) -> str:
    """Normalize text: lowercase, remove punctuation, collapse whitespace."""
    text = text.lower().strip()
    text = re.sub(r'[^\w\s]', '', text)
    text = re.sub(r'\s+', ' ', text)
    return text


def _get_ngrams(text: str, n: int) -> set:
    """Generate character n-grams from text."""
    return {text[i:i+n] for i in range(len(text) - n + 1)}
