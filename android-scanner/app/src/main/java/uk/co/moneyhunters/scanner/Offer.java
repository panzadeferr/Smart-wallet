package uk.co.moneyhunters.scanner;

/** One offer. null means "not found", never zero or "no". */
public class Offer {
    public String id, merchant, issuer, sourcePackage, sourceMethod, rewardType, currency;
    public Double rewardValue, minimumSpend, maximumReward, confidence;
    public String startDate, expiryDate, eligibleCard, terms, exclusions, stackingNotes;
    public String activationRequired = "UNKNOWN", reviewStatus = "NEEDS_REVIEW";
    public boolean demo, duplicate;
    public long createdAt, updatedAt;
}
