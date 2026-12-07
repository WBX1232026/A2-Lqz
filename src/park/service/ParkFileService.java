package park.service;
import park.core.*;
import park.exception.ParkExceptions.*;
import park.model.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Saves the whole park (name, counters, visitors, staff, projects, queues,
 * history, toilets with their state) to CSV and rebuilds it on load with
 * line-level fault tolerance: bad lines are skipped with a warning.
 * String values are escaped so commas and line breaks inside a value
 * cannot corrupt the file.
 */
public class ParkFileService {
    /** Writes the park state to the given CSV file. */
    public void save(Park park, String path) {
        try (BufferedWriter w = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(path), StandardCharsets.UTF_8))) {
            // Park header: escaped name, global served counter, next project ID
            w.write(String.format("PARK,%s,%d,%d%n", escape(park.getName()), park.getGlobalServed(), park.peekNextProjectId()));

            // All known visitors (names are escaped so commas cannot break the line)
            for (Visitor v : park.getAllUniqueVisitors()) w.write(String.format("VISITOR,%d,%s,%d,%s%n", v.getId(), escape(v.getName()), v.getAge(), v.getTicketType()));

            // All staff members, not only the project operators
            for (Staff s : park.getAllStaff()) w.write(String.format("STAFF,%d,%s,%d,%s%n", s.getId(), escape(s.getName()), s.getAge(), escape(s.getPosition())));

            // Projects with state, operator and subtype, plus queue and history lines
            for (AmusementProject p : park.getAllProjects()) {
                // Operator id 0 means "no operator assigned"
                int opId = p.getOperator() == null ? 0 : p.getOperator().getId();
                w.write(String.format("PROJECT,%s,%d,%s,%d,%d,%d,%s,%d,%s%n",
                        (p instanceof Ride ? "RIDE" : "SHOW"), p.getProjectId(), escape(p.getName()), p.getMaxPerRound(),
                        p.getRoundCount(), p.getRejectedCount(), p.getState().name(), opId, escape(p.getSubType())));
                // Visitors waiting in the queue and visitors already served
                for (Visitor v : p.getQueueSnapshot()) w.write(String.format("QUEUE,%d,%d%n", p.getProjectId(), v.getId()));
                for (Visitor v : p.getHistorySnapshot()) w.write(String.format("HISTORY,%d,%d%n", p.getProjectId(), v.getId()));
            }

            // Restrooms with their current state
            for (AmusementProject.Inspectable i : park.getInspectables()) {
                if (i instanceof Restroom restroom) w.write(String.format("TOILET,%s,%s%n", escape(restroom.getFacilityName()), restroom.getState().name()));
            }
            System.out.println("Saved to " + path);
        } catch (IOException e) { System.out.println("Save failed: " + e.getMessage()); }
    }

    /** Reads the CSV file and rebuilds a Park, or throws ParkLoadException. */
    public Park load(String path) throws ParkLoadException {
        File file = new File(path);
        if (!file.exists()) throw new ParkLoadException("File not found", List.of(path));

        // Collected problems: the load continues and reports them at the end
        List<String> problems = new ArrayList<>();
        String parkName = "Restored";
        int nextId = 1000, globalServed = 0;
        // Temporary maps filled while reading; the Park is built afterwards
        Map<Integer, Visitor> visitors = new LinkedHashMap<>();
        Map<Integer, Staff> staff = new LinkedHashMap<>();
        Map<Integer, AmusementProject> projects = new LinkedHashMap<>();
        List<String[]> toiletRecords = new ArrayList<>();
        // Queue/history lines are kept aside and resolved after all records are read
        List<String[]> qLines = new ArrayList<>(), hLines = new ArrayList<>();

        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isBlank()) continue; // Ignore empty lines
                String[] f = splitCsv(line);
                try {
                    switch (f[0]) {
                        // Park header line; missing fields fall back to defaults so old backups stay readable
                        case "PARK" -> {
                            if (f.length > 1) parkName = f[1];
                            if (f.length > 2) globalServed = Integer.parseInt(f[2]);
                            if (f.length > 3) nextId = Integer.parseInt(f[3]);
                        }
                        // Legacy header of the very first backup format
                        case "META" -> { if (f.length > 2) nextId = Integer.parseInt(f[2]); }
                        // A visitor record
                        case "VISITOR" -> visitors.put(Integer.parseInt(f[1]), new Visitor(Integer.parseInt(f[1]), f[2], Integer.parseInt(f[3]), Types.TicketType.valueOf(f[4])));
                        // A staff record
                        case "STAFF" -> staff.put(Integer.parseInt(f[1]), new Staff(Integer.parseInt(f[1]), f[2], Integer.parseInt(f[3]), f[4]));
                        // A project record; missing optional fields use safe defaults
                        case "PROJECT" -> {
                            int id = Integer.parseInt(f[2]); int max = Integer.parseInt(f[4]);
                            int rounds = Integer.parseInt(f[5]); int rej = Integer.parseInt(f[6]);
                            // 10+ fields: state, operator, subtype; 9 fields: state and operator; 8 fields: legacy operator only
                            Types.FacilityState st = Types.FacilityState.IDLE;
                            int opId = 0;
                            String subType = "Restored";
                            if (f.length > 7 && isState(f[7])) {
                                st = Types.FacilityState.valueOf(f[7]);
                                if (f.length > 8) opId = Integer.parseInt(f[8]);
                                if (f.length > 9) subType = f[9];
                            } else if (f.length > 7) {
                                opId = Integer.parseInt(f[7]); // legacy layout: no state, no subtype
                            }

                            AmusementProject p = f[1].equals("RIDE") ? new Ride(id, f[3], max, subType) : new Show(id, f[3], max, subType);
                            p.restoreRounds(rounds); p.restoreRejected(rej); p.restoreState(st);
                            // A missing STAFF record must not drop the whole project
                            if (opId != 0) {
                                if (staff.containsKey(opId)) p.assignOperator(staff.get(opId));
                                else problems.add("Project " + id + " skipped operator " + opId + " (STAFF record missing)");
                            }
                            projects.put(id, p);
                        }
                        case "TOILET" -> toiletRecords.add(f);
                        case "QUEUE" -> qLines.add(f);
                        case "HISTORY" -> hLines.add(f);
                        default -> problems.add("Unknown record type: " + line);
                    }
                } catch (Exception ex) { problems.add("Bad line: " + line); } // One bad line must not abort the load
            }

            // Rebuild queues; bad lines are skipped with a warning instead of aborting
            for (String[] f : qLines) {
                try {
                    AmusementProject p = projects.get(Integer.parseInt(f[1]));
                    int vId = Integer.parseInt(f[2]);
                    if (p != null && visitors.containsKey(vId)) p.enqueue(visitors.get(vId));
                    else problems.add("Skipped missing visitor for queue: " + vId);
                } catch (Exception ex) { problems.add("Skipped bad queue line: " + String.join(",", f)); }
            }
            // Rebuild history with the same skip policy
            for (String[] f : hLines) {
                try {
                    AmusementProject p = projects.get(Integer.parseInt(f[1]));
                    int vId = Integer.parseInt(f[2]);
                    if (p != null && visitors.containsKey(vId)) p.restoreHistory(visitors.get(vId));
                    else problems.add("Skipped missing visitor for history: " + vId);
                } catch (Exception ex) { problems.add("Skipped bad history line: " + String.join(",", f)); }
            }

            // Reject the file entirely if it contained no usable data at all
            if (projects.isEmpty() && visitors.isEmpty()) throw new ParkLoadException("No valid data to load", problems);

            // Repair the global counter so it always matches the total history
            int totalHistory = 0;
            for (AmusementProject p : projects.values()) totalHistory += p.getHistorySize();
            if (globalServed != totalHistory) {
                problems.add("Global served counter was " + globalServed + " but total history is " + totalHistory + "; counter corrected.");
                globalServed = totalHistory;
            }

            System.out.println("Loaded from " + path);
            // Build the park and attach the restrooms with their saved state
            Park restored = Park.restore(parkName, new ArrayList<>(projects.values()), new ArrayList<>(staff.values()), new ArrayList<>(visitors.values()), nextId, globalServed);
            for (String[] f : toiletRecords) {
                try {
                    Restroom restroom = new Restroom(f[1]);
                    if (f.length > 2) restroom.restoreState(Types.FacilityState.valueOf(f[2]));
                    restored.registerInspectable(restroom);
                } catch (Exception ex) { problems.add("Skipped bad toilet line: " + String.join(",", f)); }
            }

            // Report skipped records as warnings instead of failing silently
            if (!problems.isEmpty()) {
                System.out.println("Warning: loaded with " + problems.size() + " issues:");
                problems.forEach(p -> System.out.println("  - " + p));
            }
            return restored;
        } catch (IOException e) {
            throw new ParkLoadException("IO Failure", List.of(e.getMessage()));
        }
    }

    /** True when the field is one of the facility state names (legacy backups omit it). */
    private static boolean isState(String value) {
        for (Types.FacilityState state : Types.FacilityState.values()) {
            if (state.name().equals(value)) return true;
        }
        return false;
    }

    /** Escapes backslash, comma and line breaks so a value stays inside one field. */
    private static String escape(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\")
                .replace(",", "\\,")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    /** Splits a CSV line on unescaped commas and unescapes every field. */
    private static String[] splitCsv(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean escaped = false;
        for (char ch : line.toCharArray()) {
            if (escaped) {
                switch (ch) {
                    case 'n' -> current.append('\n');
                    case 'r' -> current.append('\r');
                    default -> current.append(ch);
                }
                escaped = false;
            } else if (ch == '\\') {
                escaped = true;
            } else if (ch == ',') {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        if (escaped) current.append('\\');
        fields.add(current.toString());
        return fields.toArray(new String[0]);
    }
}
