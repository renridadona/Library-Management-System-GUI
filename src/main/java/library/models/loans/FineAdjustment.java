package main.java.library.models.loans;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class FineAdjustment {
    private int id;
    private int fineId;
    private String fineDisplayName;
    private BigDecimal previousAmount;
    private BigDecimal newAmount;
    private int adjustedByStaffId;
    private String adjustedByStaffName;
    private LocalDateTime adjustedAt;
    private String reason;

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getFineId() {
        return fineId;
    }

    public void setFineId(int fineId) {
        this.fineId = fineId;
    }

    public String getFineDisplayName() {
        return fineDisplayName;
    }

    public void setFineDisplayName(String fineDisplayName) {
        this.fineDisplayName = fineDisplayName;
    }

    public BigDecimal getPreviousAmount() {
        return previousAmount;
    }

    public void setPreviousAmount(BigDecimal previousAmount) {
        this.previousAmount = previousAmount;
    }

    public BigDecimal getNewAmount() {
        return newAmount;
    }

    public void setNewAmount(BigDecimal newAmount) {
        this.newAmount = newAmount;
    }

    public int getAdjustedByStaffId() {
        return adjustedByStaffId;
    }

    public void setAdjustedByStaffId(int adjustedByStaffId) {
        this.adjustedByStaffId = adjustedByStaffId;
    }

    public String getAdjustedByStaffName() {
        return adjustedByStaffName;
    }

    public void setAdjustedByStaffName(String adjustedByStaffName) {
        this.adjustedByStaffName = adjustedByStaffName;
    }

    public LocalDateTime getAdjustedAt() {
        return adjustedAt;
    }

    public void setAdjustedAt(LocalDateTime adjustedAt) {
        this.adjustedAt = adjustedAt;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}