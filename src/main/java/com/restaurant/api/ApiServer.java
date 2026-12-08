package com.restaurant.api;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.restaurant.billing.Money;
import com.restaurant.exception.ItemNotFoundException;
import com.restaurant.exception.OrderNotFoundException;
import com.restaurant.exception.ReservationConflictException;
import com.restaurant.exception.TableUnavailableException;
import com.restaurant.model.Bill;
import com.restaurant.model.MenuCategory;
import com.restaurant.model.MenuItem;
import com.restaurant.model.Order;
import com.restaurant.model.OrderLine;
import com.restaurant.model.Reservation;
import com.restaurant.model.Table;
import com.restaurant.repository.OrderRepository;
import com.restaurant.repository.ReservationRepository;
import com.restaurant.service.BillingService;
import com.restaurant.service.MenuService;
import com.restaurant.service.OrderService;
import com.restaurant.service.ReservationService;
import com.restaurant.service.TableService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.Executors;

/**
 * Stream D (live API): embedded HTTP server exposing the existing service
 * layer as JSON. Uses the service/repository <em>interfaces</em> only — no
 * interface or model changes. The static UI in {@code live/} talks to this;
 * the standalone demo in {@code docs/} is untouched.
 *
 * <p>Bookings enter PENDING (staff approval). Statuses live in
 * {@link BookingMetaStore} because {@code model/Reservation} (Stream C) has
 * no status field.
 */
public final class ApiServer {
  private final MenuService menus;
  private final TableService tables;
  private final ReservationService reservations;
  private final OrderService orders;
  private final BillingService billing;
  private final OrderRepository orderRepo;
  private final ReservationRepository reservationRepo;
  private final BookingMetaStore meta;
  private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
  private final Path webRoot = Path.of("live").toAbsolutePath().normalize();

  public ApiServer(
      MenuService menus, TableService tableService, ReservationService reservationService,
      OrderService orderService, BillingService billingService,
      OrderRepository orderRepo, ReservationRepository reservationRepo) {
    this.menus = menus;
    this.tables = tableService;
    this.reservations = reservationService;
    this.orders = orderService;
    this.billing = billingService;
    this.orderRepo = orderRepo;
    this.reservationRepo = reservationRepo;
    this.meta = new BookingMetaStore();
  }

  public void start(int port) throws IOException {
    HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
    server.createContext("/api/", this::handleApi);
    server.createContext("/", this::handleStatic);
    server.setExecutor(Executors.newCachedThreadPool());
    server.start();
    System.out.println("Restaurant API on http://localhost:" + port + "  (UI at /)");
  }

  // ---------- routing ----------

  private void handleApi(HttpExchange ex) throws IOException {
    String path = ex.getRequestURI().getPath().substring("/api/".length());
    String method = ex.getRequestMethod().toUpperCase();
    try {
      cors(ex);
      if (method.equals("OPTIONS")) {
        send(ex, 204, "");
        return;
      }
      route(ex, method, path);
    } catch (IllegalArgumentException e) {
      send(ex, 400, Map.of("error", e.getMessage()));
    } catch (OrderNotFoundException | ItemNotFoundException e) {
      send(ex, 404, Map.of("error", e.getMessage()));
    } catch (ReservationConflictException | TableUnavailableException | IllegalStateException e) {
      send(ex, 409, Map.of("error", e.getMessage()));
    } catch (Exception e) {
      send(ex, 500, Map.of("error", "Internal error: " + e.getMessage()));
    }
  }

  private void route(HttpExchange ex, String method, String path) throws IOException {
    Map<String, String> q = query(ex);
    JsonObject body = body(ex);
    switch (method + " " + path) {
      case "GET health" -> send(ex, 200, Map.of("status", "ok", "time", LocalDateTime.now().toString()));
      case "GET menu" -> send(ex, 200, menuDto());
      case "POST menu/categories" -> send(ex, 201, categoryDto(menus.addCategory(reqStr(body, "name"))));
      case "POST menu/items" -> send(ex, 201, addMenuItem(body));
      case "DELETE menu/items" -> { menus.removeItem(reqStr(q, "id")); send(ex, 200, Map.of("ok", true)); }
      case "GET tables" -> send(ex, 200, tables.getAllTables().stream().map(ApiServer::tableDto).toList());
      case "POST tables" -> send(ex, 201, tableDto(tables.addTable(reqInt(body, "number"), reqInt(body, "capacity"))));
      case "DELETE tables" -> { tables.removeTable(reqInt(q, "number")); send(ex, 200, Map.of("ok", true)); }
      case "POST tables/seat" -> { tables.seat(reqInt(body, "number")); send(ex, 200, Map.of("ok", true)); }
      case "POST tables/release" -> { tables.release(reqInt(body, "number")); send(ex, 200, Map.of("ok", true)); }
      case "GET reservations" -> send(ex, 200, listBookings(optDate(q, "date"), q.get("phone")));
      case "GET availability" -> send(ex, 200, tables.getAvailableTables(
          parseDateTime(reqStr(q, "dateTime")), reqInt(q, "partySize")).stream()
          .map(t -> Map.of("number", (Object) t.getTableNumber(), "capacity", (Object) t.getCapacity()))
          .toList());
      case "POST reservations" -> send(ex, 201, createBooking(body));
      case "POST reservations/confirm" -> send(ex, 200, transition(reqStr(body, "id"), "PENDING", "CONFIRMED"));
      case "POST reservations/decline" -> send(ex, 200, closeBooking(reqStr(body, "id"), new String[] {"PENDING"}, "CANCELLED"));
      case "POST reservations/cancel" -> send(ex, 200, closeBooking(reqStr(body, "id"), new String[] {"PENDING", "CONFIRMED", "ARRIVED"}, "CANCELLED"));
      case "POST reservations/arrive" -> send(ex, 200, transition(reqStr(body, "id"), "CONFIRMED", "ARRIVED"));
      case "POST reservations/seat" -> send(ex, 200, seatBooking(reqStr(body, "id")));
      case "POST reservations/noshow" -> send(ex, 200, closeBooking(reqStr(body, "id"), new String[] {"CONFIRMED", "ARRIVED"}, "NO_SHOW"));
      case "GET orders/active" -> send(ex, 200, orderDto(activeOrder(reqInt(q, "table"))));
      case "POST orders/open" -> send(ex, 200, orderDto(openOrGet(reqInt(body, "tableNumber"))));
      case "POST orders/lines" -> send(ex, 201, lineDto(orders.addItem(reqStr(body, "orderId"), reqStr(body, "itemId"), reqInt(body, "qty"), optStr(body, "note"))));
      case "POST orders/lines/qty" -> send(ex, 200, changeQty(body));
      case "DELETE orders/lines" -> { orders.removeLine(reqStr(q, "orderId"), reqStr(q, "lineId")); send(ex, 200, Map.of("ok", true)); }
      case "GET bill" -> send(ex, 200, billDto(billFor(q)));
      case "POST bill/split" -> send(ex, 200, Map.of("shares", splitBill(reqStr(body, "orderId"), reqInt(body, "people"))));
      case "POST bill/pay" -> send(ex, 200, pay(reqInt(body, "tableNumber")));
      case "GET sales" -> send(ex, 200, sales(optDate(q, "date")));
      default -> send(ex, 404, Map.of("error", "Unknown endpoint: " + method + " " + path));
    }
  }

  // ---------- bookings (service + meta statuses) ----------

  private Map<String, Object> createBooking(JsonObject body) {
    String guest = reqStr(body, "guestName");
    String phone = reqStr(body, "phone");
    int party = reqInt(body, "partySize");
    LocalDateTime when = parseDateTime(reqStr(body, "dateTime"));
    Table table;
    if (body.has("tableNumber") && !body.get("tableNumber").isJsonNull()) {
      int no = body.get("tableNumber").getAsInt();
      table = tables.getAllTables().stream()
          .filter(t -> t.getTableNumber() == no)
          .findFirst()
          .orElseThrow(() -> new IllegalArgumentException("Table " + no + " does not exist"));
    } else {
      table = tables.getAvailableTables(when, party).stream()
          .findFirst()
          .orElseThrow(() -> new ReservationConflictException("No table fits that party size and time"));
    }
    Reservation r = reservations.reserve(guest, phone, party, when, table.getTableNumber());
    meta.setStatus(r.getId(), "PENDING");
    return bookingDto(r, "PENDING");
  }

  private List<Map<String, Object>> listBookings(LocalDate date, String phone) {
    List<Map<String, Object>> out = new ArrayList<>();
    for (Reservation r : reservations.listByDate(date)) {
      out.add(bookingDto(r, meta.statusOf(r.getId())));
    }
    for (BookingMetaStore.ClosedBooking c : meta.closedSnapshot().values()) {
      if (LocalDateTime.parse(c.dateTime()).toLocalDate().equals(date)) {
        out.add(Map.of("id", c.id(), "ref", ref(c.id()), "guestName", c.guestName(),
            "phone", c.phone(), "partySize", c.partySize(), "dateTime", c.dateTime(),
            "tableNumber", c.tableNumber(), "status", c.status()));
      }
    }
    if (phone != null && !phone.isBlank()) {
      String p = phone.trim();
      out.removeIf(b -> !((String) b.get("phone")).equals(p));
    }
    out.sort((a, b) -> ((String) a.get("dateTime")).compareTo((String) b.get("dateTime")));
    return out;
  }

  private Map<String, Object> transition(String id, String from, String to) {
    Reservation r = reservationRepo.findById(id)
        .orElseThrow(() -> new IllegalArgumentException("Reservation " + id + " does not exist"));
    if (!meta.statusOf(id).equals(from)) {
      throw new IllegalStateException("Only " + from + " bookings can move to " + to);
    }
    meta.setStatus(id, to);
    return bookingDto(r, to);
  }

  private Map<String, Object> closeBooking(String id, String[] allowed, String terminal) {
    Reservation r = reservationRepo.findById(id)
        .orElseThrow(() -> new IllegalArgumentException("Reservation " + id + " does not exist"));
    String st = meta.statusOf(id);
    boolean ok = false;
    for (String a : allowed) {
      if (st.equals(a)) {
        ok = true;
      }
    }
    if (!ok) {
      throw new IllegalStateException("Booking is " + st + ", cannot close it that way");
    }
    meta.snapshotClosed(id, r.getGuestName(), r.getPhone(), r.getPartySize(),
        r.getDateTime().toString(), r.getTableNumber(), terminal);
    reservations.cancel(id);
    return Map.of("id", id, "ref", ref(id), "status", terminal);
  }

  private Map<String, Object> seatBooking(String id) {
    Reservation r = reservationRepo.findById(id)
        .orElseThrow(() -> new IllegalArgumentException("Reservation " + id + " does not exist"));
    String st = meta.statusOf(id);
    if (!st.equals("CONFIRMED") && !st.equals("ARRIVED")) {
      throw new IllegalStateException("Only confirmed or arrived bookings can be seated");
    }
    int no = r.getTableNumber();
    try {
      tables.seat(no);
    } catch (TableUnavailableException e) {
      if (!e.getMessage().contains("already occupied")) {
        throw e;
      }
    }
    Order order = openOrGet(no);
    meta.setStatus(id, "SEATED");
    return Map.of("booking", bookingDto(r, "SEATED"), "orderId", order.getId());
  }

  // ---------- orders & billing ----------

  private Order activeOrder(int tableNo) {
    return orders.getActiveOrder(tableNo)
        .orElseThrow(() -> new OrderNotFoundException("No active order for table " + tableNo));
  }

  private Order openOrGet(int tableNo) {
    Optional<Order> active = orders.getActiveOrder(tableNo);
    return active.orElseGet(() -> orders.openOrder(tableNo));
  }

  private Map<String, Object> changeQty(JsonObject body) {
    String orderId = reqStr(body, "orderId");
    String lineId = reqStr(body, "lineId");
    int qty = reqInt(body, "qty");
    if (qty < 0) {
      throw new IllegalArgumentException("qty must be >= 0, was " + qty);
    }
    Order order = orderRepo.findById(orderId)
        .orElseThrow(() -> new OrderNotFoundException(orderId));
    order.changeQuantity(lineId, qty);
    orderRepo.save(order);
    return orderDto(order);
  }

  private Bill billFor(Map<String, String> q) {
    if (q.containsKey("orderId")) {
      return billing.generateBill(q.get("orderId"));
    }
    return billing.generateBill(activeOrder(reqInt(q, "table")).getId());
  }

  private Map<String, Object> pay(int tableNo) {
    Order order = activeOrder(tableNo);
    Bill bill = billing.generateBill(order.getId());
    orders.markPaid(order.getId());
    for (Reservation r : reservationRepo.findAll()) {
      if (r.getTableNumber() == tableNo && meta.statusOf(r.getId()).equals("SEATED")) {
        meta.snapshotClosed(r.getId(), r.getGuestName(), r.getPhone(), r.getPartySize(),
            r.getDateTime().toString(), r.getTableNumber(), "COMPLETED");
        reservations.cancel(r.getId());
      }
    }
    tables.release(tableNo);
    return billDto(bill);
  }

  private List<BigDecimal> splitBill(String orderId, int people) {
    if (people <= 0) {
      throw new IllegalArgumentException("people must be > 0, was " + people);
    }
    BigDecimal total = Money.rounded(billing.generateBill(orderId).getGrandTotal());
    long cents = total.movePointRight(2).longValueExact();
    long each = cents / people;
    long rem = cents % people;
    List<BigDecimal> shares = new ArrayList<>(people);
    for (int i = 0; i < people; i++) {
      long c = each + (i < rem ? 1 : 0);
      shares.add(Money.rounded(BigDecimal.valueOf(c).movePointLeft(2)));
    }
    return shares;
  }

  private Map<String, Object> sales(LocalDate date) {
    BigDecimal revenue = BigDecimal.ZERO;
    Map<String, BigDecimal> byCategory = new TreeMap<>();
    Map<String, Integer> top = new LinkedHashMap<>();
    int paid = 0;
    for (Order o : orderRepo.findAll()) {
      if (o.getStatus().toString().equals("PAID") && o.getCreatedAt().toLocalDate().equals(date)) {
        paid++;
        Bill b = billing.generateBill(o.getId());
        revenue = revenue.add(b.getGrandTotal());
        for (OrderLine l : o.getLines()) {
          String cat = l.getItem().getCategory().getName();
          BigDecimal t = l.getItem().getPrice().multiply(BigDecimal.valueOf(l.getQuantity()));
          byCategory.merge(cat, t, BigDecimal::add);
          top.merge(l.getItem().getName(), l.getQuantity(), Integer::sum);
        }
      }
    }
    List<Map<String, Object>> topItems = top.entrySet().stream()
        .sorted((a, b) -> b.getValue() - a.getValue())
        .limit(3)
        .map(e -> Map.<String, Object>of("name", e.getKey(), "qty", e.getValue()))
        .toList();
    return Map.of("date", date.toString(), "paidOrders", paid,
        "revenue", revenue, "byCategory", byCategory, "topItems", topItems);
  }

  // ---------- DTOs ----------

  private Map<String, Object> menuDto() {
    List<Map<String, Object>> cats = new ArrayList<>();
    List<Map<String, Object>> items = new ArrayList<>();
    for (MenuCategory c : menus.getCategories()) {
      cats.add(categoryDto(c));
      for (MenuItem i : c.getItems()) {
        items.add(Map.of("id", i.getId(), "name", i.getName(), "price", i.getPrice(),
            "categoryId", c.getId(), "category", c.getName()));
      }
    }
    return Map.of("categories", cats, "items", items);
  }

  private static Map<String, Object> categoryDto(MenuCategory c) {
    return Map.of("id", c.getId(), "name", c.getName());
  }

  private Map<String, Object> addMenuItem(JsonObject body) {
    String catRef = reqStr(body, "category");
    MenuCategory cat = menus.getCategories().stream()
        .filter(c -> c.getId().equals(catRef) || c.getName().equalsIgnoreCase(catRef))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Unknown category: " + catRef));
    MenuItem item = menus.addItem(cat.getId(), reqStr(body, "name"), body.get("price").getAsBigDecimal());
    return Map.of("id", item.getId(), "name", item.getName(), "price", item.getPrice(),
        "categoryId", cat.getId(), "category", cat.getName());
  }

  private static Map<String, Object> tableDto(Table t) {
    return Map.of("number", t.getTableNumber(), "capacity", t.getCapacity(),
        "status", t.getStatus().toString());
  }

  private static String ref(String id) {
    return id.length() >= 8 ? id.substring(0, 8).toUpperCase() : id.toUpperCase();
  }

  private Map<String, Object> bookingDto(Reservation r, String status) {
    return Map.of("id", r.getId(), "ref", ref(r.getId()), "guestName", r.getGuestName(),
        "phone", r.getPhone(), "partySize", r.getPartySize(),
        "dateTime", r.getDateTime().toString(), "tableNumber", r.getTableNumber(),
        "status", status);
  }

  private static Map<String, Object> lineDto(OrderLine l) {
    return Map.of("id", l.getId(), "itemId", l.getItem().getId(), "name", l.getItem().getName(),
        "price", l.getItem().getPrice(), "category", l.getItem().getCategory().getName(),
        "qty", l.getQuantity(), "note", l.getNote());
  }

  private static Map<String, Object> orderDto(Order o) {
    return Map.of("id", o.getId(), "tableNumber", o.getTableNumber(),
        "status", o.getStatus().toString(), "createdAt", o.getCreatedAt().toString(),
        "lines", o.getLines().stream().map(ApiServer::lineDto).toList());
  }

  private static Map<String, Object> billDto(Bill b) {
    return Map.of("orderId", b.getOrderId(), "tableNumber", b.getTableNumber(),
        "byCategory", b.getSubtotalByCategory(), "subtotal", b.getSubtotal(),
        "discount", b.getDiscountTotal(), "tax", b.getTaxTotal(),
        "service", b.getServiceCharge(), "grand", b.getGrandTotal());
  }

  // ---------- HTTP plumbing ----------

  private void handleStatic(HttpExchange ex) throws IOException {
    try {
      if (!ex.getRequestMethod().equalsIgnoreCase("GET")) {
        send(ex, 405, Map.of("error", "Method not allowed"));
        return;
      }
      String raw = ex.getRequestURI().getPath();
      if (raw.equals("/")) {
        raw = "/index.html";
      }
      Path target = webRoot.resolve(raw.substring(1)).normalize();
      if (!target.startsWith(webRoot) || !Files.isRegularFile(target)) {
        send(ex, 404, Map.of("error", "Not found. Start the server from the repo root so live/ is served."));
        return;
      }
      byte[] bytes = Files.readAllBytes(target);
      ex.getResponseHeaders().set("Content-Type", contentType(target.toString()));
      ex.sendResponseHeaders(200, bytes.length);
      try (OutputStream out = ex.getResponseBody()) {
        out.write(bytes);
      }
    } catch (Exception e) {
      send(ex, 500, Map.of("error", "Internal error: " + e.getMessage()));
    }
  }

  private static String contentType(String name) {
    if (name.endsWith(".html")) {
      return "text/html; charset=utf-8";
    }
    if (name.endsWith(".js")) {
      return "text/javascript; charset=utf-8";
    }
    if (name.endsWith(".css")) {
      return "text/css; charset=utf-8";
    }
    if (name.endsWith(".json")) {
      return "application/json";
    }
    return "application/octet-stream";
  }

  private static void cors(HttpExchange ex) {
    ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
    ex.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, DELETE, OPTIONS");
    ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
  }

  private void send(HttpExchange ex, int code, Object body) throws IOException {
    cors(ex);
    byte[] bytes = body instanceof String s
        ? s.getBytes(StandardCharsets.UTF_8)
        : gson.toJson(body).getBytes(StandardCharsets.UTF_8);
    if (!(body instanceof String)) {
      ex.getResponseHeaders().set("Content-Type", "application/json");
    }
    ex.sendResponseHeaders(code, bytes.length == 0 ? -1 : bytes.length);
    try (OutputStream out = ex.getResponseBody()) {
      out.write(bytes);
    }
  }

  private JsonObject body(HttpExchange ex) throws IOException {
    byte[] bytes = ex.getRequestBody().readAllBytes();
    if (bytes.length == 0) {
      return new JsonObject();
    }
    return JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
  }

  private static Map<String, String> query(HttpExchange ex) {
    Map<String, String> out = new LinkedHashMap<>();
    String raw = ex.getRequestURI().getRawQuery();
    if (raw == null || raw.isBlank()) {
      return out;
    }
    for (String pair : raw.split("&")) {
      int i = pair.indexOf('=');
      String k = i < 0 ? pair : pair.substring(0, i);
      String v = i < 0 ? "" : pair.substring(i + 1);
      try {
        out.put(java.net.URLDecoder.decode(k, StandardCharsets.UTF_8),
            java.net.URLDecoder.decode(v, StandardCharsets.UTF_8));
      } catch (IllegalArgumentException e) {
        out.put(k, v);
      }
    }
    return out;
  }

  private static String reqStr(JsonObject body, String name) {
    if (!body.has(name) || body.get(name).isJsonNull()
        || body.get(name).getAsString().isBlank()) {
      throw new IllegalArgumentException("Missing field: " + name);
    }
    return body.get(name).getAsString().trim();
  }

  private static String reqStr(Map<String, String> q, String name) {
    String v = q.get(name);
    if (v == null || v.isBlank()) {
      throw new IllegalArgumentException("Missing parameter: " + name);
    }
    return v.trim();
  }

  private static String optStr(JsonObject body, String name) {
    if (!body.has(name) || body.get(name).isJsonNull()) {
      return "";
    }
    return body.get(name).getAsString().trim();
  }

  private static int reqInt(JsonObject body, String name) {
    if (!body.has(name) || body.get(name).isJsonNull()) {
      throw new IllegalArgumentException("Missing field: " + name);
    }
    try {
      return body.get(name).getAsInt();
    } catch (NumberFormatException | UnsupportedOperationException e) {
      throw new IllegalArgumentException("Field " + name + " must be an integer");
    }
  }

  private static int reqInt(Map<String, String> q, String name) {
    try {
      return Integer.parseInt(reqStr(q, name));
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException("Parameter " + name + " must be an integer");
    }
  }

  private static LocalDate optDate(Map<String, String> q, String name) {
    String v = q.get(name);
    if (v == null || v.isBlank()) {
      return LocalDate.now();
    }
    return LocalDate.parse(v.trim());
  }

  private static LocalDateTime parseDateTime(String s) {
    try {
      return LocalDateTime.parse(s.trim());
    } catch (Exception e) {
      throw new IllegalArgumentException("dateTime must be ISO local date-time, e.g. 2026-12-25T19:00");
    }
  }
}
