package com.bnmit.cafe.config;

import com.bnmit.cafe.model.*;
import com.bnmit.cafe.model.enums.*;
import com.bnmit.cafe.repository.*;
import com.bnmit.cafe.service.CafeClockService;
import com.bnmit.cafe.service.CafeSettingsService;
import com.bnmit.cafe.service.SlotService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserAccountRepository userRepo;
    private final StudentRepository studentRepo;
    private final StaffRepository staffRepo;
    private final AdminRepository adminRepo;
    private final CategoryRepository categoryRepo;
    private final CafeMenuRepository menuRepo;
    private final FoodItemRepository foodRepo;
    private final TimeSlotRepository slotRepo;
    private final CafeOrderRepository orderRepo;
    private final OrderTokenRepository tokenRepo;
    private final SupportTicketRepository ticketRepo;
    private final NotificationRepository notificationRepo;
    private final CafeSettingsService settingsService;
    private final SlotService slotService;
    private final CafeClockService clockService;
    private final PasswordEncoder passwordEncoder;

    @Value("${cafe.seed.enabled:true}")
    private boolean seedEnabled;

    public DataSeeder(UserAccountRepository userRepo,
                      StudentRepository studentRepo,
                      StaffRepository staffRepo,
                      AdminRepository adminRepo,
                      CategoryRepository categoryRepo,
                      CafeMenuRepository menuRepo,
                      FoodItemRepository foodRepo,
                      TimeSlotRepository slotRepo,
                      CafeOrderRepository orderRepo,
                      OrderTokenRepository tokenRepo,
                      SupportTicketRepository ticketRepo,
                      NotificationRepository notificationRepo,
                      CafeSettingsService settingsService,
                      SlotService slotService,
                      CafeClockService clockService,
                      PasswordEncoder passwordEncoder) {
        this.userRepo = userRepo;
        this.studentRepo = studentRepo;
        this.staffRepo = staffRepo;
        this.adminRepo = adminRepo;
        this.categoryRepo = categoryRepo;
        this.menuRepo = menuRepo;
        this.foodRepo = foodRepo;
        this.slotRepo = slotRepo;
        this.orderRepo = orderRepo;
        this.tokenRepo = tokenRepo;
        this.ticketRepo = ticketRepo;
        this.notificationRepo = notificationRepo;
        this.settingsService = settingsService;
        this.slotService = slotService;
        this.clockService = clockService;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!seedEnabled) {
            return;
        }
        seedSettings();
        if (userRepo.count() > 0) {
            // Ensure slots exist for upcoming days on restart
            slotService.generateSlotsForRange(clockService.today(), 3);
            return;
        }

        log.info("Seeding BNMIT Smart Cafe initial database...");

        // 1. Seed Users
        UserAccount adminUser = userRepo.save(new UserAccount(
                "admin@bnmit.in", "admin", passwordEncoder.encode("Admin@123"),
                "Dr. Ramesh Shetty", Role.ADMIN, true));
        adminRepo.save(new Admin(adminUser, "BNM-ADM-001"));

        UserAccount staff1User = userRepo.save(new UserAccount(
                "ravi.staff@bnmit.in", "staff1", passwordEncoder.encode("Staff@123"),
                "Ravi Kumar", Role.STAFF, true));
        Staff staff1 = staffRepo.save(new Staff(staff1User, "BNM-STF-001", "Counter & Kitchen Lead", "9845011223"));

        UserAccount staff2User = userRepo.save(new UserAccount(
                "meena.staff@bnmit.in", "staff2", passwordEncoder.encode("Staff@123"),
                "Meena Devi", Role.STAFF, true));
        staffRepo.save(new Staff(staff2User, "BNM-STF-002", "Kitchen & Support Staff", "9845011224"));

        UserAccount student1User = userRepo.save(new UserAccount(
                "arjun@bnmit.in", "arjun", passwordEncoder.encode("Student@123"),
                "Arjun Rao", Role.STUDENT, true));
        Student arjun = studentRepo.save(new Student(student1User, "1BG23CS015", "Computer Science & Engg", "9880123456"));

        UserAccount student2User = userRepo.save(new UserAccount(
                "priya@bnmit.in", "priya", passwordEncoder.encode("Student@123"),
                "Priya Nair", Role.STUDENT, true));
        Student priya = studentRepo.save(new Student(student2User, "1BG23EC042", "Electronics & Comm", "9880654321"));

        // 2. Seed Categories matching user's cuisine specification
        Category catSouthBreakfast = categoryRepo.save(new Category("South Indian Classics", "South Indian", 1));
        Category catMorningBev = categoryRepo.save(new Category("Morning Beverages", "South Indian", 2));
        Category catChinese = categoryRepo.save(new Category("Chinese", "Chinese", 3));
        Category catNorthIndian = categoryRepo.save(new Category("North Indian", "North Indian", 4));
        Category catSimpleSouth = categoryRepo.save(new Category("Simple South Indian", "South Indian", 5));
        Category catSnacks = categoryRepo.save(new Category("Snacks & Chaats", "Snacks", 6));
        Category catBeverages = categoryRepo.save(new Category("Beverages & Shakes", "Snacks", 7));

        // 3. Seed Menus (EXACT user spec: Morning = South Indian, Lunch = Chinese + North Indian + Simple South Indian, Snacks = Always Available)
        CafeMenu morningMenu = menuRepo.save(new CafeMenu(
                "MORNING",
                "Morning Menu",
                "South Indian Cuisine",
                "M",
                LocalTime.of(8, 0),
                LocalTime.of(11, 30),
                false,
                1
        ));
        CafeMenu lunchMenu = menuRepo.save(new CafeMenu(
                "LUNCH",
                "Lunch Menu",
                "Chinese • North Indian • Simple South Indian",
                "L",
                LocalTime.of(12, 0),
                LocalTime.of(15, 0),
                false,
                2
        ));
        CafeMenu snacksMenu = menuRepo.save(new CafeMenu(
                "SNACKS",
                "All-Day Snacks",
                "Always Available Throughout Cafe Hours",
                "S",
                LocalTime.of(8, 0),
                LocalTime.of(18, 0),
                true,
                3
        ));

        // 4. Seed Food Items
        // ---- Morning: South Indian Cuisine ----
        List<FoodItem> morningItems = List.of(
                saveFood("Idli Vada", "Two fluffy steamed rice idlis paired with a crispy medu vada, sambar & coconut chutney.", "45.00", catSouthBreakfast, 5, true, "/images/dish-south.svg"),
                saveFood("Masala Dosa", "Golden crispy fermented crepe filled with spiced potato palya, served with red & coconut chutney.", "60.00", catSouthBreakfast, 8, true, "/images/dish-dosa.svg"),
                saveFood("Plain Dosa", "Classic crisp golden dosa served hot with aromatic tiffin sambar and chutney.", "40.00", catSouthBreakfast, 6, false, "/images/dish-dosa.svg"),
                saveFood("Set Dosa", "Three soft, spongy batter dosas served with vegetable sagu and coconut chutney.", "55.00", catSouthBreakfast, 7, false, "/images/dish-dosa.svg"),
                saveFood("Rava Idli", "Steamed semolina idlis tempered with mustard, cashew, curry leaves & carrot, served with sagu.", "45.00", catSouthBreakfast, 6, false, "/images/dish-south.svg"),
                saveFood("Rava Dosa", "Lacy crispy semolina dosa studded with green chillies, cumin & onions.", "65.00", catSouthBreakfast, 9, false, "/images/dish-dosa.svg"),
                saveFood("Khara Bath", "Savory Bengaluru-style spiced vegetable upma finished with ghee and roasted cashews.", "35.00", catSouthBreakfast, 5, false, "/images/dish-south.svg"),
                saveFood("Kesari Bath", "Warm saffron-pineapple semolina sweet dessert drizzled with pure ghee.", "35.00", catSouthBreakfast, 4, false, "/images/dish-south.svg"),
                saveFood("Chow Chow Bath", "Iconic Karnataka combo of spicy Khara Bath and sweet Kesari Bath on one plate.", "60.00", catSouthBreakfast, 6, true, "/images/dish-south.svg"),
                saveFood("Ven Pongal", "Comforting pepper-cumin rice and moong dal pongal garnished with ghee cashews.", "50.00", catSouthBreakfast, 6, false, "/images/dish-south.svg"),
                saveFood("Poori Sagu", "Three puffed whole-wheat pooris paired with mildly spiced mixed vegetable sagu.", "55.00", catSouthBreakfast, 8, false, "/images/dish-south.svg"),
                saveFood("Mangalore Buns", "Lightly sweet, pillowy banana puris served with fresh coconut chutney & sambar.", "45.00", catSouthBreakfast, 7, false, "/images/dish-south.svg"),
                saveFood("Maddur Vada", "Crunchy deep-fried onion & curry-leaf rice flour fritters — a Karnataka classic.", "30.00", catSouthBreakfast, 5, false, "/images/dish-snacks.svg"),
                saveFood("Filter Coffee", "Authentic Kumbakonam-style frothy decoction coffee served piping hot.", "25.00", catMorningBev, 3, true, "/images/dish-drink.svg"),
                saveFood("South Indian Strong Tea", "Brewed Assam tea infused with crushed ginger and cardamom.", "20.00", catMorningBev, 3, false, "/images/dish-drink.svg"),
                saveFood("Badam Milk", "Warm cardamom-saffron almond milk topped with crushed nuts.", "35.00", catMorningBev, 4, false, "/images/dish-drink.svg")
        );

        // ---- Lunch: Chinese + North Indian + Simple South Indian ----
        List<FoodItem> lunchItems = List.of(
                // Chinese
                saveFood("Veg Fried Rice", "Wok-tossed basmati rice with crunchy carrots, beans, spring onion & soy glaze.", "85.00", catChinese, 12, true, "/images/dish-chinese.svg"),
                saveFood("Schezwan Fried Rice", "Fiery Indo-Chinese fried rice tossed in house-made red chilli garlic Schezwan sauce.", "95.00", catChinese, 12, false, "/images/dish-chinese.svg"),
                saveFood("Veg Hakka Noodles", "Street-style smoky wok-fried noodles loaded with bell peppers & cabbage.", "90.00", catChinese, 12, true, "/images/dish-chinese.svg"),
                saveFood("Chilli Garlic Noodles", "Bold garlicky noodles tossed with red chilli flakes, soy & spring greens.", "95.00", catChinese, 12, false, "/images/dish-chinese.svg"),
                saveFood("Gobi Manchurian", "Crispy cauliflower florets tossed in tangy ginger-garlic soy Manchurian glaze.", "80.00", catChinese, 12, true, "/images/dish-chinese.svg"),
                saveFood("Paneer Chilli", "Golden cottage cheese cubes tossed with capsicum, onions & spicy chilli sauce.", "110.00", catChinese, 14, false, "/images/dish-chinese.svg"),
                saveFood("Veg Spring Rolls", "Crispy golden pastry rolls stuffed with seasoned stir-fried veggies & noodles.", "70.00", catChinese, 10, false, "/images/dish-chinese.svg"),
                // North Indian
                saveFood("Paneer Butter Masala & 2 Roti", "Creamy tomato-cashew butter gravy with soft paneer served with 2 hot tandoori rotis.", "130.00", catNorthIndian, 15, true, "/images/dish-north.svg"),
                saveFood("Dal Tadka & Jeera Rice", "Yellow lentil dal tempered with cumin & garlic ghee, served with fragrant jeera rice.", "100.00", catNorthIndian, 12, false, "/images/dish-north.svg"),
                saveFood("Chole Bhature", "Spiced Amritsari chickpea curry served with two fluffy golden bhature & onion salad.", "90.00", catNorthIndian, 12, true, "/images/dish-north.svg"),
                saveFood("Rajma Chawal", "Homestyle slow-simmered red kidney bean curry over steamed basmati rice.", "95.00", catNorthIndian, 10, false, "/images/dish-north.svg"),
                saveFood("Aloo Paratha with Curd", "Stuffed spiced potato flatbread toasted in butter, served with fresh curd & pickle.", "70.00", catNorthIndian, 10, false, "/images/dish-north.svg"),
                saveFood("Veg Biryani with Raita", "Layered saffron vegetable dum biryani served with cooling cucumber-mint raita.", "110.00", catNorthIndian, 12, true, "/images/dish-north.svg"),
                saveFood("Veg Kadhai & Butter Naan", "Mixed veggies & paneer in freshly pounded kadhai masala with butter naan.", "125.00", catNorthIndian, 15, false, "/images/dish-north.svg"),
                // Simple South Indian
                saveFood("Curd Rice", "Cooling tempered yogurt rice with pomegranate, mustard, ginger & curry leaves.", "55.00", catSimpleSouth, 5, false, "/images/dish-south.svg"),
                saveFood("Lemon Rice", "Zesty turmeric rice tossed with roasted peanuts, green chillies & fresh lemon.", "55.00", catSimpleSouth, 5, false, "/images/dish-south.svg"),
                saveFood("Puliyogare", "Traditional Karnataka tangy-spiced tamarind rice with crunchy peanuts & sesame.", "60.00", catSimpleSouth, 5, false, "/images/dish-south.svg"),
                saveFood("Bisi Bele Bath", "Classic hot lentil-rice stew cooked with veggies, tamarind & aromatic spice blend.", "65.00", catSimpleSouth, 7, true, "/images/dish-south.svg"),
                saveFood("Tomato Rice", "Savory South Indian spiced tomato bath served with crispy appalam & raita.", "55.00", catSimpleSouth, 6, false, "/images/dish-south.svg"),
                saveFood("South Indian Mini Meals", "Rice, sambar, rasam, poriyal, curd, pickle & papad — complete balanced lunch.", "95.00", catSimpleSouth, 8, false, "/images/dish-south.svg")
        );

        // ---- Snacks: Always Available ----
        List<FoodItem> snackItems = List.of(
                saveFood("Samosa (2 pcs)", "Crispy flaky golden triangles stuffed with spiced potato & green peas, with tamarind chutney.", "30.00", catSnacks, 4, true, "/images/dish-snacks.svg"),
                saveFood("Veg Puff", "Warm bakery-style puff pastry filled with peppery mixed vegetable masala.", "25.00", catSnacks, 3, false, "/images/dish-snacks.svg"),
                saveFood("Paneer Puff", "Flaky butter puff stuffed with creamy spiced paneer cubes & herbs.", "35.00", catSnacks, 3, false, "/images/dish-snacks.svg"),
                saveFood("Aloo Bonda (2 pcs)", "Crispy gram-flour battered potato dumplings served with tangy chutney.", "30.00", catSnacks, 4, false, "/images/dish-snacks.svg"),
                saveFood("Bread Pakora", "Golden chickpea-battered bread slice stuffed with spicy potato masala.", "35.00", catSnacks, 5, false, "/images/dish-snacks.svg"),
                saveFood("Masala Puri", "Bengaluru-famous warm spiced peas gravy poured over crushed crunchy puris.", "45.00", catSnacks, 6, true, "/images/dish-snacks.svg"),
                saveFood("Pani Puri", "Six crisp hollow puris served with chilled mint-coriander & sweet tamarind water.", "40.00", catSnacks, 5, false, "/images/dish-snacks.svg"),
                saveFood("Bun Butter Jam", "Soft sweet bakery bun generously slathered with salted butter & mixed fruit jam.", "30.00", catSnacks, 3, false, "/images/dish-snacks.svg"),
                saveFood("Veg Cutlet (2 pcs)", "Golden breadcrumb-crusted beetroot & vegetable patties with tomato ketchup.", "40.00", catSnacks, 5, false, "/images/dish-snacks.svg"),
                saveFood("Masala Maggi", "Hot comforting campus-favorite masala noodles tossed with veggies & butter.", "45.00", catSnacks, 7, true, "/images/dish-chinese.svg"),
                saveFood("Cheese Grilled Sandwich", "Toasted multigrain sandwich layered with veggies, green chutney & melted cheese.", "65.00", catSnacks, 8, false, "/images/dish-snacks.svg"),
                saveFood("French Fries", "Crispy salted golden potato fries served with ketchup and mayo dip.", "60.00", catSnacks, 6, false, "/images/dish-snacks.svg"),
                saveFood("Masala Chai", "Refreshing spiced Indian milk tea simmered with ginger, cardamom & cloves.", "20.00", catBeverages, 3, true, "/images/dish-drink.svg"),
                saveFood("Cold Coffee", "Chilled creamy blended coffee topped with cocoa dusting.", "55.00", catBeverages, 4, true, "/images/dish-drink.svg"),
                saveFood("Fresh Lime Soda", "Sparkling sweet-and-salt lime refresher served chilled with mint.", "35.00", catBeverages, 3, false, "/images/dish-drink.svg"),
                saveFood("Lemon Iced Tea", "Chilled black tea infused with tangy lemon and crisp mint leaves.", "40.00", catBeverages, 3, false, "/images/dish-drink.svg"),
                saveFood("Mango Milkshake", "Thick Alphonso mango milkshake blended with chilled milk & cream.", "60.00", catBeverages, 4, false, "/images/dish-drink.svg"),
                saveFood("Bottled Water", "500ml chilled packaged drinking water.", "20.00", catBeverages, 1, false, "/images/dish-drink.svg")
        );

        morningMenu.getItems().addAll(morningItems);
        lunchMenu.getItems().addAll(lunchItems);
        snacksMenu.getItems().addAll(snackItems);
        menuRepo.saveAll(List.of(morningMenu, lunchMenu, snacksMenu));

        // 5. Generate Pickup Slots for Today + Next 2 Days
        LocalDate today = clockService.today();
        slotService.generateSlotsForRange(today, 3);

        // 6. Seed Realistic Sample Orders for immediate dashboard & analytics showcase
        List<TimeSlot> todaySlots = slotRepo.findByServiceDateOrderByStartTimeAsc(today);
        List<TimeSlot> tomorrowSlots = slotRepo.findByServiceDateOrderByStartTimeAsc(today.plusDays(1));

        TimeSlot mSlot = findSlot(todaySlots, "MORNING", 0);
        TimeSlot lSlot1 = findSlot(todaySlots, "LUNCH", 1);
        TimeSlot lSlot2 = findSlot(todaySlots, "LUNCH", 2);
        TimeSlot sSlot = findSlot(todaySlots, "SNACKS", 1);
        TimeSlot tomorrowLunch = findSlot(tomorrowSlots, "LUNCH", 2);

        LocalDateTime now = clockService.now();
        if (mSlot != null) {
            seedOrder(arjun, mSlot, List.of(morningItems.get(1), morningItems.get(13)), OrderStatus.COLLECTED,
                    OrderType.IMMEDIATE, PaymentMethod.UPI_SIMULATED, now.minusHours(4), "Less spicy chutney");
            seedOrder(priya, mSlot, List.of(morningItems.get(0), morningItems.get(14)), OrderStatus.COLLECTED,
                    OrderType.IMMEDIATE, PaymentMethod.PAY_AT_COUNTER, now.minusHours(3).minusMinutes(40), "");
        }
        if (lSlot1 != null) {
            CafeOrder readyOrder = seedOrder(arjun, lSlot1, List.of(lunchItems.get(0), lunchItems.get(4)), OrderStatus.READY_FOR_PICKUP,
                    OrderType.PRE_ORDER, PaymentMethod.UPI_SIMULATED, now.minusMinutes(35), "Extra Manchurian gravy");
            seedOrder(priya, lSlot1, List.of(lunchItems.get(7)), OrderStatus.PREPARING,
                    OrderType.PRE_ORDER, PaymentMethod.CAMPUS_WALLET, now.minusMinutes(25), "No butter on roti");
            seedOrder(arjun, lSlot1, List.of(lunchItems.get(17), snackItems.get(12)), OrderStatus.COLLECTED,
                    OrderType.IMMEDIATE, PaymentMethod.PAY_AT_COUNTER, now.minusMinutes(80), "");
            seedSampleTicket(arjun, readyOrder, staff1, TicketCategory.GENERAL_ENQUIRY,
                    "Add spoon & napkins please", "Could you include extra tissue and a spoon with my pickup order?", TicketStatus.IN_PROGRESS);
        }
        if (lSlot2 != null) {
            seedOrder(priya, lSlot2, List.of(lunchItems.get(2), snackItems.get(13)), OrderStatus.ACCEPTED,
                    OrderType.PRE_ORDER, PaymentMethod.UPI_SIMULATED, now.minusMinutes(18), "Mild spice");
            seedOrder(arjun, lSlot2, List.of(lunchItems.get(9)), OrderStatus.PENDING_CONFIRMATION,
                    OrderType.PRE_ORDER, PaymentMethod.PAY_AT_COUNTER, now.minusMinutes(8), "");
        }
        if (sSlot != null) {
            seedOrder(priya, sSlot, List.of(snackItems.get(0), snackItems.get(5), snackItems.get(12)), OrderStatus.PENDING_CONFIRMATION,
                    OrderType.PRE_ORDER, PaymentMethod.PAY_AT_COUNTER, now.minusMinutes(4), "Serve hot");
            seedOrder(arjun, sSlot, List.of(snackItems.get(9), snackItems.get(13)), OrderStatus.CANCELLED,
                    OrderType.PRE_ORDER, PaymentMethod.PAY_AT_COUNTER, now.minusMinutes(50), "");
        }
        if (tomorrowLunch != null) {
            seedOrder(arjun, tomorrowLunch, List.of(lunchItems.get(12), lunchItems.get(14)), OrderStatus.PENDING_CONFIRMATION,
                    OrderType.PRE_ORDER, PaymentMethod.UPI_SIMULATED, now.minusMinutes(10), "Advance booking for lab break");
        }

        // Seed Historical Orders for Trend Chart (last 3 days)
        for (int d = 1; d <= 3; d++) {
            LocalDate pastDate = today.minusDays(d);
            TimeSlot pastMorning = slotRepo.save(new TimeSlot(morningMenu, pastDate, LocalTime.of(9, 0), LocalTime.of(9, 30),
                    20, LocalDateTime.of(pastDate, LocalTime.of(8, 50))));
            TimeSlot pastLunch = slotRepo.save(new TimeSlot(lunchMenu, pastDate, LocalTime.of(13, 0), LocalTime.of(13, 30),
                    30, LocalDateTime.of(pastDate, LocalTime.of(12, 50))));
            seedOrder(arjun, pastMorning, List.of(morningItems.get(1), morningItems.get(13)), OrderStatus.COLLECTED,
                    OrderType.IMMEDIATE, PaymentMethod.UPI_SIMULATED, LocalDateTime.of(pastDate, LocalTime.of(8, 40)), "");
            seedOrder(priya, pastLunch, List.of(lunchItems.get(7), lunchItems.get(14)), OrderStatus.COLLECTED,
                    OrderType.PRE_ORDER, PaymentMethod.CAMPUS_WALLET, LocalDateTime.of(pastDate, LocalTime.of(11, 15)), "");
            seedOrder(arjun, pastLunch, List.of(lunchItems.get(0), lunchItems.get(4)), OrderStatus.COLLECTED,
                    OrderType.PRE_ORDER, PaymentMethod.PAY_AT_COUNTER, LocalDateTime.of(pastDate, LocalTime.of(12, 20)), "");
        }

        // Welcome notification
        notificationRepo.save(new Notification(
                arjun.getUser(),
                "Welcome to BNMIT Smart Cafe!",
                "Morning South Indian, Lunch (Chinese, North Indian & Simple South Indian), and Always-Available Snacks are ready for pre-order.",
                NotificationType.ORDER,
                null
        ));
        notificationRepo.save(new Notification(
                staff1User,
                "Cafe Dashboard Ready",
                "Incoming orders, token verification, and quick availability toggles are live.",
                NotificationType.ORDER,
                null
        ));

        log.info("BNMIT Smart Cafe seed completed: {} food items, {} menus.", foodRepo.count(), menuRepo.count());
    }

    private void seedSettings() {
        settingsService.ensureDefault(CafeSettingsService.KEY_OPENING_TIME, "08:00", "Daily cafe opening time (IST)");
        settingsService.ensureDefault(CafeSettingsService.KEY_CLOSING_TIME, "18:00", "Daily cafe closing time (IST)");
        settingsService.ensureDefault(CafeSettingsService.KEY_ORDER_DEADLINE_MINUTES, "10", "Minutes before pickup slot start when ordering closes");
        settingsService.ensureDefault(CafeSettingsService.KEY_CANCEL_CUTOFF_MINUTES, "15", "Minutes before pickup slot start when students may cancel");
        settingsService.ensureDefault(CafeSettingsService.KEY_PRE_ORDER_DAYS_AHEAD, "2", "How many days ahead students can pre-order");
        settingsService.ensureDefault(CafeSettingsService.KEY_CAFE_PHONE, "+91 80 2671 1781", "Cafe counter contact number");
        settingsService.ensureDefault(CafeSettingsService.KEY_CAFE_LOCATION, "Ground Floor, Main Block, BNMIT Bengaluru", "Cafe pickup counter location");
        settingsService.ensureDefault(CafeSettingsService.KEY_ANNOUNCEMENT, "Fresh Filter Coffee & Masala Dosa every morning • Chinese & North Indian specials for Lunch • Snacks always available!", "Live announcement banner");
    }

    private FoodItem saveFood(String name, String desc, String price, Category cat, int prepMins, boolean featured, String image) {
        return foodRepo.save(new FoodItem(name, desc, new BigDecimal(price), cat, prepMins, featured, image));
    }

    private TimeSlot findSlot(List<TimeSlot> slots, String menuCode, int index) {
        List<TimeSlot> filtered = slots.stream().filter(s -> s.getMenu().getMenuCode().equalsIgnoreCase(menuCode)).toList();
        if (filtered.isEmpty()) return null;
        return filtered.get(Math.min(index, filtered.size() - 1));
    }

    private CafeOrder seedOrder(Student student, TimeSlot slot, List<FoodItem> items,
                                OrderStatus status, OrderType type, PaymentMethod method,
                                LocalDateTime placedAt, String instructions) {
        if (status != OrderStatus.CANCELLED && status != OrderStatus.REJECTED) {
            slot.setReservedCount(slot.getReservedCount() + 1);
        }
        int seq = slot.getNextTokenSeq() + 1;
        slot.setNextTokenSeq(seq);
        slotRepo.save(slot);

        String tokenNumber = String.format("%s%03d", slot.getTokenPrefix(), seq);
        String code = "ORD-" + slot.getServiceDate().toString().replace("-", "") + "-" + tokenNumber + "-"
                + UUID.randomUUID().toString().substring(0, 4).toUpperCase();

        CafeOrder order = new CafeOrder();
        order.setOrderCode(code);
        order.setStudent(student);
        order.setTimeSlot(slot);
        order.setServiceDate(slot.getServiceDate());
        order.setOrderType(type);
        order.setStatus(status);
        order.setSpecialInstructions(instructions);
        order.setPlacedAt(placedAt);
        order.setUpdatedAt(placedAt);

        BigDecimal total = BigDecimal.ZERO;
        for (FoodItem fi : items) {
            OrderItem oi = new OrderItem(fi, 1);
            order.addItem(oi);
            total = total.add(oi.getLineTotal());
        }
        order.setTotalAmount(total);

        if (status == OrderStatus.ACCEPTED || status == OrderStatus.PREPARING || status == OrderStatus.READY_FOR_PICKUP || status == OrderStatus.COLLECTED) {
            order.setAcceptedAt(placedAt.plusMinutes(2));
        }
        if (status == OrderStatus.PREPARING || status == OrderStatus.READY_FOR_PICKUP || status == OrderStatus.COLLECTED) {
            order.setPreparingAt(placedAt.plusMinutes(5));
        }
        if (status == OrderStatus.READY_FOR_PICKUP || status == OrderStatus.COLLECTED) {
            order.setReadyAt(placedAt.plusMinutes(14));
        }
        if (status == OrderStatus.COLLECTED) {
            order.setCollectedAt(placedAt.plusMinutes(19));
        }
        if (status == OrderStatus.CANCELLED) {
            order.setCancelledAt(placedAt.plusMinutes(3));
            order.setCancellationReason("Schedule changed");
        }

        order = orderRepo.save(order);

        String qr = "BNMIT|" + code + "|" + tokenNumber + "|" + slot.getServiceDate();
        OrderToken token = new OrderToken(order, slot, tokenNumber, qr, placedAt);
        tokenRepo.save(token);
        order.setToken(token);

        PaymentStatus payStatus = switch (status) {
            case COLLECTED -> PaymentStatus.PAID;
            case CANCELLED -> method == PaymentMethod.PAY_AT_COUNTER ? PaymentStatus.FAILED : PaymentStatus.REFUND_PENDING;
            default -> method == PaymentMethod.PAY_AT_COUNTER ? PaymentStatus.PENDING : PaymentStatus.PAID;
        };
        Payment payment = new Payment(order, total, method, payStatus,
                method == PaymentMethod.PAY_AT_COUNTER ? "COUNTER-" + tokenNumber : "TXN-SEED-" + tokenNumber,
                payStatus == PaymentStatus.PAID ? placedAt : null);
        order.setPayment(payment);
        return orderRepo.save(order);
    }

    private void seedSampleTicket(Student student, CafeOrder order, Staff staff, TicketCategory cat,
                                  String subject, String desc, TicketStatus status) {
        SupportTicket t = new SupportTicket();
        t.setTicketCode("TKT-DEMO01");
        t.setStudent(student);
        t.setOrder(order);
        t.setCategory(cat);
        t.setSubject(subject);
        t.setDescription(desc);
        t.setStatus(status);
        t.setAssignedStaff(staff);
        t.getMessages().add(new SupportMessage(t, student.getUser(), desc));
        t.getMessages().add(new SupportMessage(t, staff.getUser(), "Sure Arjun! Extra tissues and spoons are packed with token " + order.getToken().getTokenNumber() + "."));
        ticketRepo.save(t);
    }
}
