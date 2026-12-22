package com.newera.pos.application;

import static com.newera.pos.application.Uc4Fakes.answers;
import static com.newera.pos.application.Uc4Fakes.fake;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.Uc4Fakes.FakeEmployeeList;
import com.newera.pos.application.Uc4Fakes.FakeHR;
import com.newera.pos.application.Uc4Fakes.FakeSettings;
import com.newera.pos.application.Uc4Fakes.RecordingLog;
import com.newera.pos.application.interfaces.AccountingQueue;
import com.newera.pos.application.interfaces.CatalogSource;
import com.newera.pos.application.interfaces.EmployeeList;
import com.newera.pos.application.interfaces.ItemRepository;
import com.newera.pos.application.interfaces.SessionLookup;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.StoreResult;
import com.newera.pos.domain.store.Store;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests of ManagerHandler.confirmSessionReview (Contract 29, FR-75). The store database is a fake: it answers
 * the lookup and the write that a test sets, and remembers the reviews it was asked to record.
 */
class ManagerHandlerTest {

    FakeHR hr;
    SessionLookup lookup;
    StoreResult writeAnswer;
    List<String> recorded;                     // "<sessionID>/<managerID>/<reason>"
    List<String> lookups;
    ManagerHandler handler;

    @BeforeEach
    void setUp() {
        hr = new FakeHR();
        lookup = SessionLookup.TO_REVIEW;
        writeAnswer = StoreResult.OK;
        recorded = new ArrayList<>();
        lookups = new ArrayList<>();
        StoreDatabaseSync sync = fake(StoreDatabaseSync.class, answers(
                "findSessionToReview", a -> { lookups.add((String) a[0]); return lookup; },
                "recordSessionReview", a -> { recorded.add(a[0] + "/" + a[1] + "/" + a[2]); return writeAnswer; }));
        ManagerApproval approval = new ManagerApproval(hr, new FakeEmployeeList(), new Store("NewEra"));
        handler = new ManagerHandler(approval, sync, fake(ItemRepository.class, answers()),
                fake(EmployeeList.class, answers()), fake(AccountingQueue.class, answers()),
                fake(CatalogSource.class, answers()), new FakeSettings(), null, null, new RecordingLog());
    }

    // TC-UC4-50: a store manager reviews a session that is to review: the review is recorded with who and why (FR-75)
    @Test
    void TC_UC4_50_review_is_recorded() {
        ReviewResult result = handler.confirmSessionReview("S-1", "E-200", "9999", "counted again");

        assertEquals(ReviewResult.OK, result);
        assertEquals(List.of("S-1/E-200/counted again"), recorded);
    }

    // TC-UC4-51: an empty or blank reason is refused before anything else is asked (Contract 29)
    @Test
    void TC_UC4_51_empty_reason_is_refused() {
        assertEquals(ReviewResult.INVALID_REASON, handler.confirmSessionReview("S-1", "E-200", "9999", ""));
        assertEquals(ReviewResult.INVALID_REASON, handler.confirmSessionReview("S-1", "E-200", "9999", "   "));
        assertEquals(ReviewResult.INVALID_REASON, handler.confirmSessionReview("S-1", "E-200", "9999", null));
        assertEquals(0, hr.checks);
        assertTrue(lookups.isEmpty());
    }

    // TC-UC4-52: a cashier, a wrong PIN or an unknown ID are not approved: the store database is not touched (BR-04, NFR-07)
    @Test
    void TC_UC4_52_not_a_store_manager_is_refused() {
        assertEquals(ReviewResult.NOT_APPROVED, handler.confirmSessionReview("S-1", "E-100", "1234", "reason"));
        assertEquals(ReviewResult.NOT_APPROVED, handler.confirmSessionReview("S-1", "E-200", "0000", "reason"));
        assertEquals(ReviewResult.NOT_APPROVED, handler.confirmSessionReview("S-1", "E-999", "9999", "reason"));
        assertTrue(lookups.isEmpty());
        assertTrue(recorded.isEmpty());
    }

    // TC-UC4-53: the store database is not available when the session is looked up: 409, nothing recorded (AD-05)
    @Test
    void TC_UC4_53_store_database_down_at_lookup() {
        lookup = SessionLookup.NOT_AVAILABLE;

        assertEquals(ReviewResult.STORE_NOT_AVAILABLE, handler.confirmSessionReview("S-1", "E-200", "9999", "reason"));
        assertTrue(recorded.isEmpty());
    }

    // TC-UC4-54: a session that is not to review (already reviewed, or no difference above the limit): 409 (Contract 29)
    @Test
    void TC_UC4_54_session_not_to_review_is_refused() {
        lookup = SessionLookup.NOT_TO_REVIEW;

        assertEquals(ReviewResult.NOT_TO_REVIEW, handler.confirmSessionReview("S-1", "E-200", "9999", "reason"));
        assertTrue(recorded.isEmpty());
    }

    // TC-UC4-58: no session with this ID in the store database: 404, nothing is recorded (Contract 29 precondition)
    @Test
    void TC_UC4_58_unknown_session_is_not_found() {
        lookup = SessionLookup.NOT_FOUND;

        assertEquals(ReviewResult.NOT_FOUND, handler.confirmSessionReview("S-X", "E-200", "9999", "reason"));
        assertTrue(recorded.isEmpty());
    }

    // TC-UC4-55: a review from another register was faster: the write answers NOT_TO_REVIEW and the answer is 409 (DSD)
    @Test
    void TC_UC4_55_other_register_was_faster() {
        writeAnswer = StoreResult.NOT_TO_REVIEW;

        assertEquals(ReviewResult.NOT_TO_REVIEW, handler.confirmSessionReview("S-1", "E-200", "9999", "reason"));
    }

    // TC-UC4-56: the store database goes down between the lookup and the write: 409 (AD-05)
    @Test
    void TC_UC4_56_store_database_down_at_write() {
        writeAnswer = StoreResult.NOT_AVAILABLE;

        assertEquals(ReviewResult.STORE_NOT_AVAILABLE, handler.confirmSessionReview("S-1", "E-200", "9999", "reason"));
    }

    // TC-UC4-57: the PIN is never given to the store database (NFR-08)
    @Test
    void TC_UC4_57_pin_is_not_passed_to_the_store_database() {
        handler.confirmSessionReview("S-1", "E-200", "9999", "reason");

        for (String entry : recorded) {
            assertTrue(!entry.contains("9999"));
        }
        for (String entry : lookups) {
            assertTrue(!entry.contains("9999"));
        }
    }
}
