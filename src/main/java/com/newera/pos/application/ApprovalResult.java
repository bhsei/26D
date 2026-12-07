package com.newera.pos.application;

import com.newera.pos.domain.store.Employee;

/**
 * ApprovalResult: answer of {@code ManagerApproval.check(managerID, pin)} (DSD confirmSessionReview and the other
 * approvals, BR-04). OK with the store manager, or REFUSED (not found, not an active store manager, wrong PIN):
 * the reason is not given. The PIN is never part of the result (NFR-08).
 */
public record ApprovalResult(Status status, Employee manager) {

    public enum Status { OK, REFUSED }

    public static ApprovalResult ok(Employee manager) {
        return new ApprovalResult(Status.OK, manager);
    }

    public static ApprovalResult refused() {
        return new ApprovalResult(Status.REFUSED, null);
    }
}
