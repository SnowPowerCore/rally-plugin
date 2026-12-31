package com.rally.infrastructure.inv;

/**
 * One item placement inside an inventory definition: either a referenceId lookup or an inline
 * material/amount.
 */
public final class InvSlot {

    private int slot;
    private String referenceId = null;
    private String material = null;
    private Integer amount = null;

    public int slot() {
        return slot;
    }

    public String referenceId() {
        return referenceId;
    }

    public String material() {
        return material;
    }

    public Integer amount() {
        return amount;
    }
}
