// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import ca.kava.it.sentryrack.model.LogRepository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * JUnit tests for LogRepository.
 * Checks where rack logs are written and which fields they hold.
 */
public class LogRepositoryUnitTest {

    @SuppressWarnings("unchecked")
    private Map<String, Object> entryAt(Map<String, Object> updates, String path) {
        return (Map<String, Object>) updates.get(path);
    }

    // 1. The two places a log lives in
    @Test
    public void paths_topLevelAndUnderTheRack() {
        assertEquals("/logs/log1", LogRepository.topLevelPath("log1"));
        assertEquals("/racks/rack1/logs/log1", LogRepository.rackPath("rack1", "log1"));
    }

    // 2. A created rack is logged in both places with the same entry
    @Test
    public void addRackCreated_writesBothCopies() {
        Map<String, Object> updates = new HashMap<>();

        LogRepository.addRackCreated(updates, "log1", "rack1", "Rack 1", "loc1", "user1", 5000);

        assertEquals(2, updates.size());
        assertEquals(entryAt(updates, "/logs/log1"), entryAt(updates, "/racks/rack1/logs/log1"));
    }

    // 3. The created entry holds who, what, where and when
    @Test
    public void addRackCreated_entryHasTheAgreedFields() {
        Map<String, Object> updates = new HashMap<>();

        LogRepository.addRackCreated(updates, "log1", "rack1", "Rack 1", "loc1", "user1", 5000);
        Map<String, Object> entry = entryAt(updates, "/logs/log1");

        assertEquals("RACK_CREATED", entry.get("type"));
        assertEquals("rack1", entry.get("rackId"));
        assertEquals("Rack 1", entry.get("rackName"));
        assertEquals("loc1", entry.get("locationId"));
        assertEquals("user1", entry.get("userId"));
        assertEquals(5000L, entry.get("timestamp"));
    }

    // 4. A deleted rack is logged only at the top level, so the log survives the delete
    @Test
    public void addRackDeleted_writesOnlyTheTopLevelCopy() {
        Map<String, Object> updates = new HashMap<>();

        LogRepository.addRackDeleted(updates, "log2", "rack1", "Rack 1", "loc1", "user1", 6000);

        assertEquals(1, updates.size());
        assertTrue(updates.containsKey("/logs/log2"));
        assertFalse(updates.containsKey("/racks/rack1/logs/log2"));
    }

    // 5. The deleted entry has its own type and keeps the rack name
    @Test
    public void addRackDeleted_entryKeepsTheRackName() {
        Map<String, Object> updates = new HashMap<>();

        LogRepository.addRackDeleted(updates, "log2", "rack1", "Rack 1", "loc1", "user1", 6000);
        Map<String, Object> entry = entryAt(updates, "/logs/log2");

        assertEquals("RACK_DELETED", entry.get("type"));
        assertEquals("Rack 1", entry.get("rackName"));
        assertEquals(6000L, entry.get("timestamp"));
    }

    // 6. A missing location is saved as an empty text, not as null
    @Test
    public void addRackCreated_missingLocation_isSavedAsEmptyText() {
        Map<String, Object> updates = new HashMap<>();

        LogRepository.addRackCreated(updates, "log1", "rack1", "Rack 1", null, "user1", 5000);

        assertEquals("", entryAt(updates, "/logs/log1").get("locationId"));
    }
}
