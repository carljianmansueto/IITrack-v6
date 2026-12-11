package com.iitrack.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Item implements Serializable {
    private static final long serialVersionUID = 2L;

    private final String id;
    private String ref;
    private String name;
    private String type;
    private String category;
    private String location;
    private String description;
    private LocalDateTime date;
    private String status;
    private final String ownerId;
    private String ownerName;
    private String imagePath;
    private String storage;
    private double latitude;
    private double longitude;
    private final List<Claim> claims;
    private String verifyQuestion;
    private String verifyAnswer;
    private String returnedTo;
    private Claim approvedClaim;
    /** The place the reporter typed in when the location is "Others". */
    private String locationDetail = "";

    public Item(String id, String ref, String name, String type, String category, String location, String description,
                LocalDateTime date, String status, String ownerId, String ownerName, String imagePath,
                String storage, double latitude, double longitude, String verifyQuestion, String verifyAnswer) {
        this.id = id;
        this.ref = ref;
        this.name = name;
        this.type = type;
        this.category = category;
        this.location = location;
        this.description = description;
        this.date = date;
        this.status = status;
        this.ownerId = ownerId;
        this.ownerName = ownerName;
        this.imagePath = imagePath == null ? "" : imagePath;
        this.storage = storage == null ? "" : storage;
        this.latitude = latitude;
        this.longitude = longitude;
        this.claims = new ArrayList<>();
        this.verifyQuestion = verifyQuestion == null ? "" : verifyQuestion;
        this.verifyAnswer = verifyAnswer == null ? "" : verifyAnswer;
        this.returnedTo = "";
    }

    public String getId() { return id; }
    public String getRef() { return ref; }
    public void setRef(String ref) { this.ref = ref; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getLocationDetail() { return locationDetail == null ? "" : locationDetail; }
    public void setLocationDetail(String detail) { this.locationDetail = detail == null ? "" : detail.trim(); }
    /** The place in words: "CCS", or "Others: Gymnasium" when the reporter typed one in. */
    public String place() {
        return "Others".equals(location) ? (getLocationDetail().isBlank() ? "Others" : "Others: " + getLocationDetail()) : location;
    }
    /** Two typed places only count as the same place when the words match. */
    public String placeKey() {
        return "Others".equals(location) ? "others:" + getLocationDetail().toLowerCase() : location;
    }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDateTime getDate() { return date; }
    public void setDate(LocalDateTime date) { this.date = date; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getOwnerId() { return ownerId; }
    public String getOwnerName() { return ownerName; }
    public void setOwnerName(String ownerName) { this.ownerName = ownerName; }
    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath == null ? "" : imagePath; }
    public String getStorage() { return storage; }
    public void setStorage(String storage) { this.storage = storage; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public List<Claim> getClaims() { return claims; }
    /** Private to the finder: never shown on the public board. */
    public String getVerifyQuestion() { return verifyQuestion; }
    public void setVerifyQuestion(String value) { this.verifyQuestion = value == null ? "" : value; }
    public String getVerifyAnswer() { return verifyAnswer; }
    public void setVerifyAnswer(String value) { this.verifyAnswer = value == null ? "" : value; }
    public String getReturnedTo() { return returnedTo == null ? "" : returnedTo; }
    public void setReturnedTo(String userId) { this.returnedTo = userId == null ? "" : userId; }
    /** Open = still looking for its owner. "Claimed" = a claimant was approved and the handoff is pending. */
    public boolean isOpen() { return "Open".equals(status); }
    public boolean isClaimed() { return "Claimed".equals(status); }
    /** The approval that moved this item to Claimed, kept so the finder can reopen the claim. */
    public Claim getApprovedClaim() { return approvedClaim; }
    public void setApprovedClaim(Claim claim) { this.approvedClaim = claim; }
}
