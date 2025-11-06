package assignment2;
//Save as WarehouseApp.java
import java.util.*;
import java.time.*;

public class WarehouseApp {
 // Storage
 private final Map<String, Item> items = new LinkedHashMap<>();
 private final Map<String, Location> locations = new LinkedHashMap<>();
 // key = itemId + "::" + locationId
 private final Map<String, InventoryRecord> inventory = new HashMap<>();
 private final Map<String, PickList> pickLists = new LinkedHashMap<>();
 private final Map<String, Pack> packs = new LinkedHashMap<>();
 private final Map<String, Shipment> shipments = new LinkedHashMap<>();

 private final Scanner in = new Scanner(System.in);

 public static void main(String[] args) {
     new WarehouseApp().run();
 }

 private void run() {
     System.out.println("=== Warehouse Operations Console ===");
     boolean running = true;
     while (running) {
         showMenu();
         String choice = in.nextLine().trim();
         switch (choice) {
             case "1": addItem(); break;
             case "2": addLocation(); break;
             case "3": adjustInventory(); break;
             case "4": createPickList(); break;
             case "5": recordPick(); break;
             case "6": createPack(); break;
             case "7": shipOrder(); break;
             case "8": inventorySummary(); break;
             case "9": running = false; System.out.println("Exiting."); break;
             default: System.out.println("Invalid choice. Enter 1-9."); break;
         }
     }
 }

 private void showMenu() {
     System.out.println("\nMenu:");
     System.out.println("1) Add Item");
     System.out.println("2) Add Location");
     System.out.println("3) Adjust Inventory");
     System.out.println("4) Create Pick List");
     System.out.println("5) Record Pick");
     System.out.println("6) Create Pack");
     System.out.println("7) Ship Order");
     System.out.println("8) Inventory Summary");
     System.out.println("9) Exit");
     System.out.print("Choice: ");
 }

 // ---------- Menu operations ----------
 private void addItem() {
     System.out.print("Item ID: ");
     String id = readNonEmpty();
     if (items.containsKey(id)) { System.out.println("Item already exists."); return; }
     System.out.print("Name: ");
     String name = readNonEmpty();
     System.out.print("Description (optional): ");
     String desc = in.nextLine().trim();
     Item item = new Item(id, name, desc);
     items.put(id, item);
     System.out.println("Item added.");
 }

 private void addLocation() {
     System.out.print("Location ID: ");
     String id = readNonEmpty();
     if (locations.containsKey(id)) { System.out.println("Location already exists."); return; }
     System.out.print("Name: ");
     String name = readNonEmpty();
     System.out.print("Description (optional): ");
     String desc = in.nextLine().trim();
     Location loc = new Location(id, name, desc);
     locations.put(id, loc);
     System.out.println("Location added.");
 }

 private void adjustInventory() {
     System.out.print("Item ID: "); String itemId = readNonEmpty();
     Item item = items.get(itemId);
     if (item == null) { System.out.println("Unknown item."); return; }
     System.out.print("Location ID: "); String locId = readNonEmpty();
     Location loc = locations.get(locId);
     if (loc == null) { System.out.println("Unknown location."); return; }
     System.out.print("Adjustment (positive to add, negative to remove): ");
     Integer delta = readIntMaybeNegative();
     if (delta == null) { System.out.println("Invalid number."); return; }
     InventoryRecord rec = getOrCreateInventory(item, loc);
     rec.adjustOnHand(delta);
     System.out.printf("Inventory adjusted. Item %s @ %s => onHand=%d, allocated=%d\n",
             item.getId(), loc.getId(), rec.getOnHandQty(), rec.getAllocatedQty());
 }

 private void createPickList() {
     System.out.print("Enter PickList ID: "); String plId = readNonEmpty();
     if (pickLists.containsKey(plId)) { System.out.println("PickList exists."); return; }
     PickList pl = new PickList(plId);
     while (true) {
         System.out.print("Add Pick Task? (y/n): ");
         String yn = in.nextLine().trim().toLowerCase();
         if (!yn.equals("y")) break;
         System.out.print("Item ID: "); String itemId = readNonEmpty();
         Item item = items.get(itemId);
         if (item == null) { System.out.println("Unknown item."); continue; }
         System.out.print("Location ID: "); String locId = readNonEmpty();
         Location loc = locations.get(locId);
         if (loc == null) { System.out.println("Unknown location."); continue; }
         System.out.print("Quantity requested: "); Integer qty = readPositiveInt();
         if (qty == null) { System.out.println("Invalid qty."); continue; }
         InventoryRecord rec = inventory.get(key(itemId, locId));
         int available = rec == null ? 0 : rec.available();
         if (available < qty) {
             System.out.printf("Insufficient available inventory for Item %s at %s (available=%d). Cannot add task.\n",
                     itemId, locId, available);
             continue;
         }
         // allocate now (business rule: create only if sufficient on-hand exists)
         rec.allocate(qty);
         PickTask t = new PickTask(UUID.randomUUID().toString(), item, loc, qty);
         pl.addTask(t);
         System.out.println("Pick task added & allocated.");
     }
     if (pl.getTasks().isEmpty()) {
         System.out.println("No tasks added. PickList discarded.");
         // release allocated? none allocated if no tasks
         return;
     }
     pickLists.put(plId, pl);
     System.out.println("PickList " + plId + " created with " + pl.getTasks().size() + " tasks.");
     showPickListSummary(pl);
     showInventorySnapshot();
 }

 private void recordPick() {
     System.out.print("PickList ID: "); String plId = readNonEmpty();
     PickList pl = pickLists.get(plId);
     if (pl == null) { System.out.println("Unknown PickList."); return; }
     System.out.println("Tasks for PickList " + plId + ":");
     for (int i=0;i<pl.getTasks().size();i++){
         PickTask t = pl.getTasks().get(i);
         System.out.printf("%d) TaskId=%s Item=%s Loc=%s Req=%d Picked=%d\n", i+1, t.getId(), t.getItem().getId(), t.getLocation().getId(), t.getQuantityRequested(), t.getQuantityPicked());
     }
     System.out.print("Enter task number to record pick (or 0 to finish): ");
     Integer idx = readNonNegativeInt();
     if (idx == null) { System.out.println("Invalid number."); return; }
     if (idx == 0) return;
     if (idx < 1 || idx > pl.getTasks().size()) { System.out.println("Invalid task number."); return; }
     PickTask t = pl.getTasks().get(idx-1);
     System.out.print("Quantity picked for this task: ");
     Integer q = readNonNegativeInt();
     if (q == null) { System.out.println("Invalid number."); return; }
     if (q > t.getQuantityRequested()) {
         System.out.println("Picked quantity cannot exceed requested. Use up to requested.");
         return;
     }
     // reduce on-hand by picked qty and release allocation difference
     InventoryRecord rec = inventory.get(key(t.getItem().getId(), t.getLocation().getId()));
     if (rec == null) { System.out.println("Inventory record missing."); return; }
     // picked decreases onHand permanently (moving to staging); allocation decreases by requested then maybe release remainder
     int prevPicked = t.getQuantityPicked();
     int deltaPick = q - prevPicked;
     if (deltaPick > 0) {
         // need to ensure onHand has enough beyond previous pick
         if (rec.getOnHandQty() < deltaPick) {
             System.out.printf("Not enough on-hand to pick %d (onHand=%d). Pick aborted.\n", deltaPick, rec.getOnHandQty());
             return;
         }
         rec.adjustOnHand(-deltaPick);
     } else if (deltaPick < 0) {
         // if decreasing recorded pick, return items to onHand
         rec.adjustOnHand(-deltaPick); // deltaPick negative => add back
     }
     // adjust allocations: originally fully allocated at creation; remaining allocation should be decreased by q (picked) and any leftover allocation released
     int allocatedBefore = rec.getAllocatedQty();
     // rec.allocate and releaseAllocation operate on underlying allocated field;
     // we will reduce allocated by (q - prevPicked) if q > prevPicked, else allocate +? Simpler: release allocation equal to (requested - q) for that task.
     int release = t.getQuantityRequested() - q;
     if (release > 0) rec.releaseAllocation(release);
     // record pick
     t.recordPick(q);
     System.out.println("Pick recorded.");
     showPickListSummary(pl);
     showInventorySnapshot();
 }

 private void createPack() {
     System.out.print("Pack ID: "); String packId = readNonEmpty();
     if (packs.containsKey(packId)) { System.out.println("Pack exists."); return; }
     System.out.print("PickList ID to pack: "); String plId = readNonEmpty();
     PickList pl = pickLists.get(plId);
     if (pl == null) { System.out.println("Unknown picklist."); return; }
     // Check that at least one task has been picked (non-zero picked)
     boolean anyPicked = pl.getTasks().stream().anyMatch(t -> t.getQuantityPicked() > 0);
     if (!anyPicked) { System.out.println("No items have been picked for this picklist. Cannot create pack."); return; }
     Pack pack = new Pack(packId, pl);
     // confirm the pack lines based on picks (packing confirms picked quantities)
     for (PickTask t : pl.getTasks()) {
         if (t.getQuantityPicked() > 0) {
             pack.addPackLine(t.getItem(), t.getQuantityPicked());
         }
     }
     packs.put(packId, pack);
     pack.confirmPack();
     System.out.println("Pack created and confirmed.");
     showPackSummary(pack);
     showInventorySnapshot();
 }

 private void shipOrder() {
     System.out.print("Shipment ID: "); String shipId = readNonEmpty();
     if (shipments.containsKey(shipId)) { System.out.println("Shipment exists."); return; }
     System.out.print("Pack ID to ship: "); String packId = readNonEmpty();
     Pack pack = packs.get(packId);
     if (pack == null) { System.out.println("Unknown pack."); return; }
     if (!pack.isConfirmed()) { System.out.println("Pack not confirmed. Cannot ship."); return; }
     System.out.print("Carrier name: "); String carrier = readNonEmpty();
     Shipment s = new Shipment(shipId, pack, carrier);
     s.ship();
     shipments.put(shipId, s);
     System.out.println("Shipment created and marked shipped.");
     showShipmentManifest(s);
 }

 private void inventorySummary() {
     showInventorySnapshot();
 }

 // ---------- Helper methods ----------
 private InventoryRecord getOrCreateInventory(Item item, Location loc) {
     String k = key(item.getId(), loc.getId());
     InventoryRecord rec = inventory.get(k);
     if (rec == null) {
         rec = new InventoryRecord(item, loc, 0, 0);
         inventory.put(k, rec);
     }
     return rec;
 }

 private String key(String itemId, String locId) { return itemId + "::" + locId; }

 private void showInventorySnapshot() {
     System.out.println("\n--- Inventory Snapshot (by Item & Location) ---");
     if (inventory.isEmpty()) { System.out.println("(no inventory records)"); return; }
     System.out.printf("%-10s %-10s %8s %8s %8s\n","Item","Location","OnHand","Allocated","Available");
     List<InventoryRecord> list = new ArrayList<>(inventory.values());
     list.sort(Comparator.comparing(r -> r.getItem().getId()));
     for (InventoryRecord r : list) {
         System.out.printf("%-10s %-10s %8d %8d %8d\n",
                 r.getItem().getId(), r.getLocation().getId(), r.getOnHandQty(), r.getAllocatedQty(), r.available());
     }
 }

 private void showPickListSummary(PickList pl) {
     System.out.println("\n--- PickList Summary: " + pl.getId() + " ---");
     System.out.printf("%-36s %-8s %-8s %-8s %-10s\n","TaskId","Item","Loc","Req","Picked");
     for (PickTask t : pl.getTasks()) {
         System.out.printf("%-36s %-8s %-8s %-8d %-10d\n", t.getId(), t.getItem().getId(), t.getLocation().getId(), t.getQuantityRequested(), t.getQuantityPicked());
     }
     long totalReq = pl.getTasks().stream().mapToInt(PickTask::getQuantityRequested).sum();
     long totalPicked = pl.getTasks().stream().mapToInt(PickTask::getQuantityPicked).sum();
     System.out.printf("Totals => Requested=%d, Picked=%d, Discrepancy=%d\n", totalReq, totalPicked, totalReq - totalPicked);
 }

 private void showPackSummary(Pack pack) {
     System.out.println("\n--- Pack Summary: " + pack.getId() + " ---");
     System.out.printf("%-12s %8s\n","Item","Quantity");
     for (Map.Entry<Item, Integer> e : pack.getPackLines().entrySet()) {
         System.out.printf("%-12s %8d\n", e.getKey().getId(), e.getValue());
     }
     int total = pack.getPackLines().values().stream().mapToInt(Integer::intValue).sum();
     System.out.println("Total items in pack: " + total);
 }

 private void showShipmentManifest(Shipment s) {
     System.out.println("\n--- Shipment Manifest: " + s.getId() + " ---");
     System.out.println("Carrier: " + s.getCarrier());
     System.out.println("Shipped On: " + s.getShippedOn());
     System.out.printf("%-12s %8s\n","Item","Quantity");
     Map<Item,Integer> summ = s.getPack().getPackLines();
     summ.forEach((it,qty)-> System.out.printf("%-12s %8d\n", it.getId(), qty));
     int total = summ.values().stream().mapToInt(Integer::intValue).sum();
     System.out.println("Total Qty Shipped: " + total);
 }

 // ---------- Input helpers ----------
 private String readNonEmpty() {
     String s;
     do {
         s = in.nextLine().trim();
         if (s.isEmpty()) System.out.print("Cannot be empty. Try again: ");
     } while (s.isEmpty());
     return s;
 }
 private Integer readPositiveInt() {
     String s = in.nextLine().trim();
     try {
         int v = Integer.parseInt(s);
         if (v <= 0) return null;
         return v;
     } catch (Exception e) { return null; }
 }
 private Integer readNonNegativeInt() {
     String s = in.nextLine().trim();
     try {
         int v = Integer.parseInt(s);
         if (v < 0) return null;
         return v;
     } catch (Exception e) { return null; }
 }
 private Integer readIntMaybeNegative() {
     String s = in.nextLine().trim();
     try {
         return Integer.parseInt(s);
     } catch (Exception e) { return null; }
 }

 // ---------- Domain classes ----------
}

//---------- Domain class definitions (package-private) ----------

class Item {
 private final String id;
 private String name;
 private String description;
 public Item(String id, String name, String desc) {
     this.id = id; this.name = name; this.description = desc;
 }
 public String getId() { return id; }
 public String getName() { return name; }
 public String getDescription() { return description; }
 public void setName(String n) { this.name = n; }
 public void setDescription(String d) { this.description = d; }
}

class Location {
 private final String id;
 private String name;
 private String description;
 public Location(String id, String name, String desc) {
     this.id = id; this.name = name; this.description = desc;
 }
 public String getId() { return id; }
 public String getName() { return name; }
 public String getDescription() { return description; }
}

//InventoryRecord keeps onHand and allocated amounts
class InventoryRecord {
 private final Item item;
 private final Location location;
 private int onHandQty;
 private int allocatedQty;
 public InventoryRecord(Item item, Location location, int onHandQty, int allocatedQty) {
     this.item = item; this.location = location; this.onHandQty = onHandQty; this.allocatedQty = allocatedQty;
 }
 public Item getItem() { return item; }
 public Location getLocation() { return location; }
 public int getOnHandQty() { return onHandQty; }
 public int getAllocatedQty() { return allocatedQty; }
 public int available() { return onHandQty - allocatedQty; }

 // adjust onHand directly (positive or negative)
 public void adjustOnHand(int delta) {
     int newVal = this.onHandQty + delta;
     if (newVal < 0) throw new IllegalArgumentException("Insufficient on-hand to adjust by " + delta);
     this.onHandQty = newVal;
 }

 // allocate reduces available (increases allocated)
 public void allocate(int qty) {
     if (qty < 0) throw new IllegalArgumentException("Cannot allocate negative qty");
     if (available() < qty) throw new IllegalArgumentException("Not enough available to allocate");
     this.allocatedQty += qty;
 }

 // release allocated amount (e.g., when pick fails or partial)
 public void releaseAllocation(int qty) {
     if (qty < 0) throw new IllegalArgumentException("Cannot release negative qty");
     if (qty > allocatedQty) qty = allocatedQty;
     this.allocatedQty -= qty;
 }
}

//PickTask links to Item and Location and stores requested/picked counts
class PickTask {
 private final String id;
 private final Item item;
 private final Location location;
 private final int quantityRequested;
 private int quantityPicked = 0;

 public PickTask(String id, Item item, Location location, int quantityRequested) {
     this.id = id;
     this.item = item;
     this.location = location;
     this.quantityRequested = quantityRequested;
 }
 public String getId() { return id; }
 public Item getItem() { return item; }
 public Location getLocation() { return location; }
 public int getQuantityRequested() { return quantityRequested; }
 public int getQuantityPicked() { return quantityPicked; }

 public void recordPick(int qty) {
     if (qty < 0 || qty > quantityRequested) throw new IllegalArgumentException("Invalid pick qty");
     this.quantityPicked = qty;
 }
}

//Document status for simple flow control
enum Status {
 OPEN, CONFIRMED, SHIPPED, CLOSED
}

//PickList contains tasks; created only if allocation succeeded at creation
class PickList {
 private final String id;
 private final List<PickTask> tasks = new ArrayList<>();
 private Status status = Status.OPEN;
 private final LocalDateTime createdOn = LocalDateTime.now();

 public PickList(String id) { this.id = id; }
 public String getId() { return id; }
 public List<PickTask> getTasks() { return Collections.unmodifiableList(tasks); }
 public void addTask(PickTask t) { tasks.add(t); }
 public Status getStatus() { return status; }
 public void setStatus(Status s) { this.status = s; }
 public LocalDateTime getCreatedOn() { return createdOn; }
}

//Pack aggregates a PickList and holds confirmed quantities
class Pack {
 private final String id;
 private final PickList pickList;
 private final Map<Item, Integer> packLines = new LinkedHashMap<>();
 private boolean confirmed = false;

 public Pack(String id, PickList pickList) {
     this.id = id; this.pickList = pickList;
 }
 public String getId() { return id; }
 public PickList getPickList() { return pickList; }
 public Map<Item,Integer> getPackLines() { return Collections.unmodifiableMap(packLines); }

 public void addPackLine(Item item, int qty) {
     packLines.put(item, packLines.getOrDefault(item, 0) + qty);
 }

 // packing confirms picked quantities
 public void confirmPack() {
     this.confirmed = true;
     pickList.setStatus(Status.CONFIRMED);
 }
 public boolean isConfirmed() { return confirmed; }
}

//Shipment aggregates a Pack
class Shipment {
 private final String id;
 private final Pack pack;
 private final String carrier;
 private LocalDateTime shippedOn;
 private Status status = Status.OPEN;

 public Shipment(String id, Pack pack, String carrier) {
     this.id = id; this.pack = pack; this.carrier = carrier;
 }
 public String getId() { return id; }
 public Pack getPack() { return pack; }
 public String getCarrier() { return carrier; }
 public LocalDateTime getShippedOn() { return shippedOn; }
 public Status getStatus() { return status; }

 public void ship() {
     if (!pack.isConfirmed()) throw new IllegalStateException("Pack not confirmed");
     this.shippedOn = LocalDateTime.now();
     this.status = Status.SHIPPED;
     pack.getPickList().setStatus(Status.SHIPPED);
 }
}

