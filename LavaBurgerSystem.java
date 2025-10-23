import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.*;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.CompletableFuture;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.util.Duration;

public class LavaBurgerSystem extends Application {

    private BorderPane root;
    private TableView<OrderItem> orderTable;
    private Label totalLabel, orderNumberLabel, timeLabel;
    private double total = 0.0;
    private int orderCounter = 1;
    private Connection connection;
    
    // Performance optimizations
    private final ExecutorService executorService = Executors.newFixedThreadPool(4);
    private final Map<String, PreparedStatement> preparedStatementCache = new ConcurrentHashMap<>();
    
    // Cached data with thread-safe collections
    private final Map<String, Integer> salesData = new ConcurrentHashMap<>();
    private final Map<String, Integer> inventory = new ConcurrentHashMap<>();
    private final Map<String, Double[]> menuPrices = new ConcurrentHashMap<>();
    
    // Cache for frequently accessed data
    private volatile boolean dataInitialized = false;
    private final Object dataLock = new Object();

    // أصناف البيانات المساعدة
    public static class OrderItem {
        private String name;
        private double price;

        public OrderItem(String name, double price) {
            this.name = name;
            this.price = price;
        }

        public String getName() { return name; }
        public double getPrice() { return price; }
    }

    public static class SalesReport {
        private String itemName;
        private int quantity;
        private double revenue;

        public SalesReport(String itemName, int quantity, double revenue) {
            this.itemName = itemName;
            this.quantity = quantity;
            this.revenue = revenue;
        }

        public String getItemName() { return itemName; }
        public int getQuantity() { return quantity; }
        public double getRevenue() { return revenue; }
    }

    public static class InventoryItem {
        private final IntegerProperty id;
        private final StringProperty name;
        private final IntegerProperty stock;
        private final StringProperty status;

        public InventoryItem(int id, String name, int stock, String status) {
            this.id = new SimpleIntegerProperty(id);
            this.name = new SimpleStringProperty(name);
            this.stock = new SimpleIntegerProperty(stock);
            this.status = new SimpleStringProperty(status);
        }

        // Getters
        public int getId() { return id.get(); }
        public String getName() { return name.get(); }
        public int getStock() { return stock.get(); }
        public String getStatus() { return status.get(); }

        // Properties
        public IntegerProperty idProperty() { return id; }
        public StringProperty nameProperty() { return name; }
        public IntegerProperty stockProperty() { return stock; }
        public StringProperty statusProperty() { return status; }

        // Setters
        public void setId(int id) { this.id.set(id); }
        public void setName(String name) { this.name.set(name); }
        public void setStock(int stock) { this.stock.set(stock); }
        public void setStatus(String status) { this.status.set(status); }
    }

    public static class SalesRecord {
        private final IntegerProperty id;
        private final StringProperty itemName;
        private final IntegerProperty quantity;
        private final DoubleProperty price;

        public SalesRecord(int id, String itemName, int quantity, double price) {
            this.id = new SimpleIntegerProperty(id);
            this.itemName = new SimpleStringProperty(itemName);
            this.quantity = new SimpleIntegerProperty(quantity);
            this.price = new SimpleDoubleProperty(price);
        }

        public int getId() { return id.get(); }
        public String getItemName() { return itemName.get(); }
        public int getQuantity() { return quantity.get(); }
        public double getPrice() { return price.get(); }

        public IntegerProperty idProperty() { return id; }
        public StringProperty itemNameProperty() { return itemName; }
        public IntegerProperty quantityProperty() { return quantity; }
        public DoubleProperty priceProperty() { return price; }
    }

    @Override
    public void start(Stage primaryStage) {
        primaryStage.setTitle("نظام Lava Burger - نقطة البيع");

        // الاتصال بقاعدة البيانات
        connectToDatabase();

        // تهيئة البيانات
        initializeData();

        root = new BorderPane();
        root.setStyle("-fx-background-color: #f5f5f5;");

        // الشريط الجانبي
        VBox sidebar = createSidebar();
        root.setLeft(sidebar);

        // الهيدر
        VBox header = createHeader();
        root.setTop(header);

        // المحتوى الرئيسي (الصفحة الافتراضية)
        root.setCenter(createPOSPage());

        Scene scene = new Scene(root, 1200, 800);
        primaryStage.setScene(scene);
        primaryStage.show();

        // تحديث الوقت
        updateTime();
    }

    private void connectToDatabase() {
        try {
            // تحميل درايفر SQLite
            Class.forName("org.sqlite.JDBC");

            // الاتصال بقاعدة البيانات مع تحسينات الأداء
            connection = DriverManager.getConnection("jdbc:sqlite:lava_burger.db?cache_size=10000&synchronous=NORMAL&journal_mode=WAL");
            
            // تحسين إعدادات قاعدة البيانات
            try (Statement stmt = connection.createStatement()) {
                stmt.execute("PRAGMA temp_store = MEMORY");
                stmt.execute("PRAGMA cache_size = 10000");
                stmt.execute("PRAGMA synchronous = NORMAL");
                stmt.execute("PRAGMA journal_mode = WAL");
            }

            // إنشاء الجداول إذا لم تكن موجودة
            createTables();

            // تحميل آخر رقم طلب
            loadLastOrderNumber();

            System.out.println("✅ تم الاتصال بقاعدة البيانات بنجاح!");
        } catch (Exception e) {
            System.out.println("❌ خطأ في الاتصال بقاعدة البيانات: " + e.getMessage());
            showAlert("تحذير", "تعذر الاتصال بقاعدة البيانات. سيتم العمل في الوضع المحلي.");
        }
    }

    private void createTables() {
        try (Statement stmt = connection.createStatement()) {
            // جدول الطلبات مع فهارس للأداء
            String createOrdersTable = "CREATE TABLE IF NOT EXISTS orders (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "order_number INTEGER, " +
                    "order_date TEXT, " +
                    "items TEXT, " +
                    "total REAL)";

            // جدول المخزون مع فهارس
            String createInventoryTable = "CREATE TABLE IF NOT EXISTS inventory (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "item_name TEXT UNIQUE, " +
                    "quantity INTEGER, " +
                    "threshold INTEGER, " +
                    "unit TEXT)";

            // جدول المبيعات مع فهارس
            String createSalesTable = "CREATE TABLE IF NOT EXISTS sales (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "item_name TEXT, " +
                    "quantity INTEGER, " +
                    "sale_date TEXT, " +
                    "order_number INTEGER)";

            stmt.execute(createOrdersTable);
            stmt.execute(createInventoryTable);
            stmt.execute(createSalesTable);

            // إنشاء فهارس لتحسين الأداء
            try {
                stmt.execute("CREATE INDEX IF NOT EXISTS idx_sales_date ON sales(sale_date)");
                stmt.execute("CREATE INDEX IF NOT EXISTS idx_sales_item ON sales(item_name)");
                stmt.execute("CREATE INDEX IF NOT EXISTS idx_orders_date ON orders(order_date)");
            } catch (SQLException e) {
                // الفهارس قد تكون موجودة بالفعل
                System.out.println("ℹ️ فهارس قاعدة البيانات موجودة بالفعل");
            }

            // إضافة بيانات أولية للمخزون إذا كان الجدول فارغاً
            initializeInventoryData();

        } catch (SQLException e) {
            System.out.println("❌ خطأ في إنشاء الجداول: " + e.getMessage());
        }
    }

    private void initializeInventoryData() {
        try (Statement stmt = connection.createStatement()) {
            // التحقق إذا كان الجدول فارغاً
            ResultSet rs = stmt.executeQuery("SELECT COUNT(*) as count FROM inventory");
            if (rs.next() && rs.getInt("count") == 0) {
                // إضافة عناصر المخزون
                String[] inventoryItems = {
                        "INSERT OR IGNORE INTO inventory (item_name, quantity, threshold, unit) VALUES ('لحمة', 100, 20, 'كجم')",
                        "INSERT OR IGNORE INTO inventory (item_name, quantity, threshold, unit) VALUES ('خبز', 150, 30, 'قطعة')",
                        "INSERT OR IGNORE INTO inventory (item_name, quantity, threshold, unit) VALUES ('جبن', 80, 20, 'كجم')",
                        "INSERT OR IGNORE INTO inventory (item_name, quantity, threshold, unit) VALUES ('خس', 50, 15, 'كجم')",
                        "INSERT OR IGNORE INTO inventory (item_name, quantity, threshold, unit) VALUES ('طماطم', 60, 15, 'كجم')",
                        "INSERT OR IGNORE INTO inventory (item_name, quantity, threshold, unit) VALUES ('بطاطس', 70, 20, 'كجم')",
                        "INSERT OR IGNORE INTO inventory (item_name, quantity, threshold, unit) VALUES ('مشروبات', 120, 30, 'علبة')",
                        "INSERT OR IGNORE INTO inventory (item_name, quantity, threshold, unit) VALUES ('بيكون', 40, 10, 'كجم')",
                        "INSERT OR IGNORE INTO inventory (item_name, quantity, threshold, unit) VALUES ('صوص كابوتشا', 30, 10, 'لتر')",
                        "INSERT OR IGNORE INTO inventory (item_name, quantity, threshold, unit) VALUES ('صوص شيدر', 30, 10, 'لتر')",
                        "INSERT OR IGNORE INTO inventory (item_name, quantity, threshold, unit) VALUES ('صوص قيستي', 30, 10, 'لتر')",
                        "INSERT OR IGNORE INTO inventory (item_name, quantity, threshold, unit) VALUES ('صوص رانش', 30, 10, 'لتر')",
                        "INSERT OR IGNORE INTO inventory (item_name, quantity, threshold, unit) VALUES ('صوص الف جزيرة', 30, 10, 'لتر')",
                        "INSERT OR IGNORE INTO inventory (item_name, quantity, threshold, unit) VALUES ('مايونيز', 30, 10, 'لتر')",
                        "INSERT OR IGNORE INTO inventory (item_name, quantity, threshold, unit) VALUES ('موتزاريلا', 40, 10, 'كجم')",
                        "INSERT OR IGNORE INTO inventory (item_name, quantity, threshold, unit) VALUES ('تركي مدخن', 30, 10, 'كجم')",
                        "INSERT OR IGNORE INTO inventory (item_name, quantity, threshold, unit) VALUES ('دجاج', 50, 15, 'كجم')"
                };

                for (String sql : inventoryItems) {
                    stmt.execute(sql);
                }

                System.out.println("✅ تم إضافة بيانات المخزون الأولية");
            }
        } catch (SQLException e) {
            System.out.println("❌ خطأ في إضافة بيانات المخزون: " + e.getMessage());
        }
    }

    private void loadLastOrderNumber() {
        try (Statement stmt = connection.createStatement()) {
            ResultSet rs = stmt.executeQuery("SELECT MAX(order_number) as last_order FROM orders");
            if (rs.next() && rs.getInt("last_order") > 0) {
                orderCounter = rs.getInt("last_order") + 1;
                System.out.println("✅ تم تحميل آخر رقم طلب: " + orderCounter);
            }
        } catch (SQLException e) {
            System.out.println("❌ خطأ في تحميل آخر رقم طلب: " + e.getMessage());
        }
    }

    // Cache for prepared statements to improve performance
    private PreparedStatement getCachedPreparedStatement(String sql) throws SQLException {
        return preparedStatementCache.computeIfAbsent(sql, key -> {
            try {
                return connection.prepareStatement(key);
            } catch (SQLException e) {
                System.err.println("❌ خطأ في إنشاء PreparedStatement: " + e.getMessage());
                return null;
            }
        });
    }

    private void initializeData() {
        // تهيئة قائمة الأسعار (الأصناف الحالية والجديدة) - تحميل فوري
        initializeMenuPrices();

        // تحميل البيانات بشكل غير متزامن لتحسين وقت البدء
        CompletableFuture.runAsync(() -> {
            loadSalesData();
            loadInventoryFromDB();
            synchronized (dataLock) {
                dataInitialized = true;
            }
        }, executorService);
    }

    private void initializeMenuPrices() {
        // تهيئة قائمة الأسعار (الأصناف الحالية والجديدة)
        menuPrices.put("سموك تيستي", new Double[]{80.0, 130.0, 180.0});
        menuPrices.put("سموك بيكون", new Double[]{90.0, 140.0, 190.0});
        menuPrices.put("مايجي تشيز", new Double[]{100.0, 150.0, 200.0});
        menuPrices.put("ألفا زنجر", new Double[]{130.0, 130.0, 130.0});
        menuPrices.put("تشكن رانش", new Double[]{100.0, 150.0, 200.0});
        menuPrices.put("تشكن سبيشيال", new Double[]{150.0, 200.0, 250.0});
        menuPrices.put("بطاطس", new Double[]{5.0, 8.0, 10.0});
        menuPrices.put("مشروب", new Double[]{3.0, 5.0, 7.0});

        // الأصناف الجديدة من الصور
        menuPrices.put("سماير برجر", new Double[]{80.0, 130.0, 180.0});
        menuPrices.put("سماير بيكون", new Double[]{90.0, 140.0, 190.0});
        menuPrices.put("مايجي قيستي", new Double[]{100.0, 150.0, 200.0});
        menuPrices.put("ألفا برجر", new Double[]{130.0, 130.0, 130.0});
        menuPrices.put("تشكن زنجر", new Double[]{100.0, 150.0, 200.0});
        menuPrices.put("دبل لافا تشكن", new Double[]{150.0, 200.0, 250.0});
        menuPrices.put("بطاطس شيدر", new Double[]{15.0, 20.0, 25.0});
        menuPrices.put("بطاطس تشيكن", new Double[]{15.0, 20.0, 25.0});
        menuPrices.put("بطاطس سوبريم", new Double[]{15.0, 20.0, 25.0});
    }

    private void loadSalesData() {
        try {
            if (connection != null && !connection.isClosed()) {
                String sql = "SELECT item_name, SUM(quantity) as total_qty FROM sales GROUP BY item_name";
                try (PreparedStatement pstmt = getCachedPreparedStatement(sql);
                     ResultSet rs = pstmt.executeQuery()) {

                    while (rs.next()) {
                        salesData.put(rs.getString("item_name"), rs.getInt("total_qty"));
                    }

                    System.out.println("✅ تم تحميل بيانات المبيعات من قاعدة البيانات");
                }
            }
        } catch (SQLException e) {
            System.out.println("❌ خطأ في تحميل بيانات المبيعات: " + e.getMessage());
        }
    }

    private void loadInventoryFromDB() {
        try {
            if (connection != null && !connection.isClosed()) {
                String sql = "SELECT item_name, quantity FROM inventory";
                try (PreparedStatement pstmt = getCachedPreparedStatement(sql);
                     ResultSet rs = pstmt.executeQuery()) {

                    while (rs.next()) {
                        inventory.put(rs.getString("item_name"), rs.getInt("quantity"));
                    }

                    System.out.println("✅ تم تحميل بيانات المخزون من قاعدة البيانات");
                }
            } else {
                // استخدام بيانات افتراضية إذا لم يكن هناك اتصال بقاعدة البيانات
                initializeDefaultInventory();
            }
        } catch (SQLException e) {
            System.out.println("❌ خطأ في تحميل المخزون: " + e.getMessage());
            initializeDefaultInventory();
        }
    }

    private void initializeDefaultInventory() {
        inventory.put("لحمة", 100);
        inventory.put("خبز", 150);
        inventory.put("جبن", 80);
        inventory.put("خس", 50);
        inventory.put("طماطم", 60);
        inventory.put("بطاطس", 70);
        inventory.put("مشروبات", 120);
        inventory.put("بيكون", 40);
        inventory.put("صوص كابوتشا", 30);
        inventory.put("صوص شيدر", 30);
        inventory.put("صوص قيستي", 30);
        inventory.put("صوص رانش", 30);
        inventory.put("صوص الف جزيرة", 30);
        inventory.put("مايونيز", 30);
        inventory.put("موتزاريلا", 40);
        inventory.put("تركي مدخن", 30);
        inventory.put("دجاج", 50);

        System.out.println("⚠️ استخدام بيانات المخزون الافتراضية");
    }

    private VBox createSidebar() {
        VBox sidebar = new VBox(15);
        sidebar.setPadding(new Insets(20));
        sidebar.setStyle("-fx-background-color: #2c3e50;");
        sidebar.setPrefWidth(150);

        Button posBtn = new Button("نقطة البيع");
        Button reportsBtn = new Button("التقارير");
        Button inventoryBtn = new Button("المخزون");
        Button settingsBtn = new Button("الإعدادات");

        styleSidebarButton(posBtn);
        styleSidebarButton(reportsBtn);
        styleSidebarButton(inventoryBtn);
        styleSidebarButton(settingsBtn);

        posBtn.setOnAction(e -> root.setCenter(createPOSPage()));
        reportsBtn.setOnAction(e -> root.setCenter(createReportsPage()));
        inventoryBtn.setOnAction(e -> root.setCenter(createInventoryPage()));
        settingsBtn.setOnAction(e -> root.setCenter(createSettingsPage()));

        sidebar.getChildren().addAll(posBtn, reportsBtn, inventoryBtn, settingsBtn);
        return sidebar;
    }

    private void styleSidebarButton(Button button) {
        button.setPrefWidth(120);
        button.setStyle("-fx-background-color: #34495e; -fx-text-fill: white; -fx-font-size: 14;");
        button.setOnMouseEntered(e -> button.setStyle("-fx-background-color: #1abc9c; -fx-text-fill: white; -fx-font-size: 14;"));
        button.setOnMouseExited(e -> button.setStyle("-fx-background-color: #34495e; -fx-text-fill: white; -fx-font-size: 14;"));
    }

    private VBox createHeader() {
        VBox header = new VBox();
        header.setPadding(new Insets(15));
        header.setStyle("-fx-background-color: #d9534f; -fx-border-color: #d43f3a; -fx-border-width: 0 0 2 0;");

        Label title = new Label("LAVA BURGER");
        title.setFont(Font.font("Arial", FontWeight.BOLD, 28));
        title.setTextFill(Color.WHITE);

        // معلومات التاريخ والوقت ورقم الطلب
        HBox infoBox = new HBox(20);
        infoBox.setAlignment(Pos.CENTER);

        VBox dateBox = new VBox();
        Label dateTitle = new Label("التاريخ:");
        dateTitle.setTextFill(Color.WHITE);
        dateTitle.setFont(Font.font("Arial", FontWeight.BOLD, 14));
        Label dateValue = new Label(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
        dateValue.setTextFill(Color.WHITE);
        dateValue.setFont(Font.font("Arial", 14));
        dateBox.getChildren().addAll(dateTitle, dateValue);
        dateBox.setAlignment(Pos.CENTER);

        VBox orderBox = new VBox();
        Label orderTitle = new Label("رقم الطلب");
        orderTitle.setTextFill(Color.WHITE);
        orderTitle.setFont(Font.font("Arial", FontWeight.BOLD, 14));
        orderNumberLabel = new Label(String.valueOf(orderCounter));
        orderNumberLabel.setTextFill(Color.WHITE);
        orderNumberLabel.setFont(Font.font("Arial", 14));
        orderBox.getChildren().addAll(orderTitle, orderNumberLabel);
        orderBox.setAlignment(Pos.CENTER);

        VBox timeBox = new VBox();
        Label timeTitle = new Label("الوقت");
        timeTitle.setTextFill(Color.WHITE);
        timeTitle.setFont(Font.font("Arial", FontWeight.BOLD, 14));
        timeLabel = new Label(LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
        timeLabel.setTextFill(Color.WHITE);
        timeLabel.setFont(Font.font("Arial", 14));
        timeBox.getChildren().addAll(timeTitle, timeLabel);
        timeBox.setAlignment(Pos.CENTER);

        infoBox.getChildren().addAll(timeBox, orderBox, dateBox);
        header.getChildren().addAll(title, infoBox);
        header.setAlignment(Pos.CENTER);

        return header;
    }

    private Pane createPOSPage() {
        BorderPane posPane = new BorderPane();
        posPane.setPadding(new Insets(20));

        // قسم قائمة الطعام
        VBox menuSection = new VBox(10);
        menuSection.setStyle("-fx-background-color: white; -fx-border-color: #ddd; -fx-border-radius: 5; -fx-padding: 10;");

        Label menuTitle = new Label("قائمة الطعام - HOT & SPECIAL");
        menuTitle.setFont(Font.font("Arial", FontWeight.BOLD, 18));
        menuTitle.setStyle("-fx-underline: true; -fx-text-fill: #d9534f;");

        // أكورديون للبرجر اللحم
        TitledPane burgersPane = new TitledPane();
        burgersPane.setText("🍔 برجر لحم");
        burgersPane.setExpanded(true);
        burgersPane.setStyle("-fx-font-size: 14; -fx-font-weight: bold;");

        VBox burgersItems = new VBox(10);
        burgersItems.setPadding(new Insets(10));

        // عناصر البرجر اللحم
        addMenuItemWithSizes(burgersItems, "سموك تيستي", menuPrices.get("سموك تيستي"));
        addMenuItemWithSizes(burgersItems, "سموك بيكون", menuPrices.get("سموك بيكون"));
        addMenuItemWithSizes(burgersItems, "مايجي تشيز", menuPrices.get("مايجي تشيز"));
        addMenuItemWithSizes(burgersItems, "ألفا زنجر", menuPrices.get("ألفا زنجر"));
        addMenuItemWithSizes(burgersItems, "سماير برجر", menuPrices.get("سماير برجر"));
        addMenuItemWithSizes(burgersItems, "سماير بيكون", menuPrices.get("سماير بيكون"));
        addMenuItemWithSizes(burgersItems, "مايجي قيستي", menuPrices.get("مايجي قيستي"));
        addMenuItemWithSizes(burgersItems, "ألفا برجر", menuPrices.get("ألفا برجر"));

        burgersPane.setContent(burgersItems);

        // أكورديون للدجاج
        TitledPane chickenPane = new TitledPane();
        chickenPane.setText("🍗 برجر دجاج");
        chickenPane.setExpanded(false);
        chickenPane.setStyle("-fx-font-size: 14; -fx-font-weight: bold;");

        VBox chickenItems = new VBox(10);
        chickenItems.setPadding(new Insets(10));

        addMenuItemWithSizes(chickenItems, "تشكن رانش", menuPrices.get("تشكن رانش"));
        addMenuItemWithSizes(chickenItems, "تشكن سبيشيال", menuPrices.get("تشكن سبيشيال"));
        addMenuItemWithSizes(chickenItems, "تشكن زنجر", menuPrices.get("تشكن زنجر"));
        addMenuItemWithSizes(chickenItems, "دبل لافا تشكن", menuPrices.get("دبل لافا تشكن"));

        chickenPane.setContent(chickenItems);

        // أكورديون للمقبلات
        TitledPane sidesPane = new TitledPane();
        sidesPane.setText("🍟 مقبلات");
        sidesPane.setExpanded(false);
        sidesPane.setStyle("-fx-font-size: 14; -fx-font-weight: bold;");

        VBox sidesItems = new VBox(10);
        sidesItems.setPadding(new Insets(10));

        addMenuItemWithSizes(sidesItems, "بطاطس", menuPrices.get("بطاطس"));
        addMenuItemWithSizes(sidesItems, "بطاطس شيدر", menuPrices.get("بطاطس شيدر"));
        addMenuItemWithSizes(sidesItems, "بطاطس تشيكن", menuPrices.get("بطاطس تشيكن"));
        addMenuItemWithSizes(sidesItems, "بطاطس سوبريم", menuPrices.get("بطاطس سوبريم"));

        sidesPane.setContent(sidesItems);

        // أكورديون للمشروبات
        TitledPane drinksPane = new TitledPane();
        drinksPane.setText("🥤 مشروبات");
        drinksPane.setExpanded(false);
        drinksPane.setStyle("-fx-font-size: 14; -fx-font-weight: bold;");

        VBox drinksItems = new VBox(10);
        drinksItems.setPadding(new Insets(10));

        addMenuItemWithSizes(drinksItems, "مشروب", menuPrices.get("مشروب"));

        drinksPane.setContent(drinksItems);

        menuSection.getChildren().addAll(menuTitle, burgersPane, chickenPane, sidesPane, drinksPane);

        // قسم الطلبات
        VBox orderSection = new VBox(10);
        orderSection.setStyle("-fx-background-color: white; -fx-border-color: #ddd; -fx-border-radius: 5; -fx-padding: 10;");

        Label orderTitle = new Label("الطلبات الحالية");
        orderTitle.setFont(Font.font("Arial", FontWeight.BOLD, 16));
        orderTitle.setStyle("-fx-underline: true;");

        orderTable = new TableView<>();
        orderTable.setPrefHeight(300);
        orderTable.setFixedCellSize(25); // تحسين الأداء للجداول الكبيرة
        orderTable.setEditable(false);

        TableColumn<OrderItem, String> nameCol = new TableColumn<>("الاسم");
        nameCol.setCellValueFactory(new PropertyValueFactory<>("name"));
        nameCol.setPrefWidth(200);
        nameCol.setSortable(false);

        TableColumn<OrderItem, Double> priceCol = new TableColumn<>("السعر");
        priceCol.setCellValueFactory(new PropertyValueFactory<>("price"));
        priceCol.setPrefWidth(100);
        priceCol.setSortable(false);

        // تنسيق عمود السعر لعرض العملة
        priceCol.setCellFactory(column -> new TableCell<OrderItem, Double>() {
            @Override
            protected void updateItem(Double price, boolean empty) {
                super.updateItem(price, empty);
                if (empty || price == null) {
                    setText(null);
                } else {
                    setText(String.format("%.2f ج.م", price));
                }
            }
        });

        orderTable.getColumns().addAll(nameCol, priceCol);
        orderTable.setItems(FXCollections.observableArrayList());

        // أزرار إدارة الطلب
        HBox orderButtons = new HBox(10);
        Button removeButton = new Button("إزالة العنصر");
        removeButton.setStyle("-fx-background-color: #d9534f; -fx-text-fill: white;");
        removeButton.setOnAction(e -> removeSelectedItem());

        Button clearButton = new Button("مسح الطلب");
        clearButton.setStyle("-fx-background-color: #f0ad4e; -fx-text-fill: white;");
        clearButton.setOnAction(e -> clearOrder());

        orderButtons.getChildren().addAll(removeButton, clearButton);
        orderSection.getChildren().addAll(orderTitle, orderTable, orderButtons);

        // قسم المجموع والدفع
        HBox paymentSection = new HBox(20);
        paymentSection.setPadding(new Insets(15));
        paymentSection.setStyle("-fx-background-color: #eee; -fx-border-color: #ddd; -fx-border-radius: 5;");
        paymentSection.setAlignment(Pos.CENTER);

        totalLabel = new Label("المجموع: 0.00 ج.م");
        totalLabel.setFont(Font.font("Arial", FontWeight.BOLD, 16));

        Button checkoutButton = new Button("إنهاء الطلب");
        checkoutButton.setStyle("-fx-background-color: #5cb85c; -fx-text-fill: white; -fx-font-size: 16;");
        checkoutButton.setOnAction(e -> checkout());

        paymentSection.getChildren().addAll(totalLabel, checkoutButton);

        // ترتيب المكونات في واجهة نقطة البيع
        HBox centerContent = new HBox(20);
        centerContent.getChildren().addAll(menuSection, orderSection);

        posPane.setCenter(centerContent);
        posPane.setBottom(paymentSection);

        return posPane;
    }

    private void addMenuItemWithSizes(VBox container, String itemName, Double[] prices) {
        VBox itemBox = new VBox(5);
        itemBox.setStyle("-fx-border-color: #eee; -fx-border-radius: 5; -fx-padding: 10;");

        // اسم الصنف
        Label nameLabel = new Label(itemName);
        nameLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14; -fx-text-fill: #333;");

        // أزرار الأحجام
        HBox sizesBox = new HBox(10);
        sizesBox.setAlignment(Pos.CENTER_LEFT);

        String[] sizeNames = {"سنجل", "دبل", "تريبل"};
        String[] sizeLabels = {"(سنجل)", "(دبل)", "(تريبل)"};

        for (int i = 0; i < prices.length; i++) {
            Button sizeButton = new Button(sizeNames[i] + " - " + prices[i] + " ج.م");
            sizeButton.setStyle("-fx-background-color: #5cb85c; -fx-text-fill: white; -fx-font-size: 12; -fx-padding: 8;");
            sizeButton.setOnMouseEntered(e -> sizeButton.setStyle("-fx-background-color: #4cae4c; -fx-text-fill: white; -fx-font-size: 12; -fx-padding: 8;"));
            sizeButton.setOnMouseExited(e -> sizeButton.setStyle("-fx-background-color: #5cb85c; -fx-text-fill: white; -fx-font-size: 12; -fx-padding: 8;"));

            final int index = i;
            sizeButton.setOnAction(e -> addToOrder(itemName + " " + sizeLabels[index], prices[index]));

            sizesBox.getChildren().add(sizeButton);
        }

        itemBox.getChildren().addAll(nameLabel, sizesBox);
        container.getChildren().add(itemBox);
    }

    private void addToOrder(String itemName, double price) {
        OrderItem item = new OrderItem(itemName, price);
        orderTable.getItems().add(item);
        total += price;
        totalLabel.setText(String.format("المجموع: %.2f ج.م", total));
    }

    private void removeSelectedItem() {
        OrderItem selectedItem = orderTable.getSelectionModel().getSelectedItem();
        if (selectedItem != null) {
            total -= selectedItem.getPrice();
            totalLabel.setText(String.format("المجموع: %.2f ج.م", total));
            orderTable.getItems().remove(selectedItem);
        } else {
            showAlert("تحذير", "يرجى اختيار عنصر لإزالته");
        }
    }

    private void clearOrder() {
        orderTable.getItems().clear();
        total = 0;
        totalLabel.setText("المجموع: 0.00 ج.م");
    }

    private void checkout() {
        if (orderTable.getItems().isEmpty()) {
            showAlert("تحذير", "لا توجد عناصر في الطلب");
            return;
        }

        // تشغيل عملية الدفع بشكل غير متزامن
        Task<Void> checkoutTask = new Task<Void>() {
            @Override
            protected Void call() throws Exception {
                if (connection != null && !connection.isClosed()) {
                    // استخدام batch operations لتحسين الأداء
                    connection.setAutoCommit(false);
                    
                    try {
                        String items = "";
                        String insertSales = "INSERT INTO sales (item_name, quantity, sale_date, order_number) VALUES (?, ?, ?, ?)";
                        String insertOrder = "INSERT INTO orders (order_number, order_date, items, total) VALUES (?, ?, ?, ?)";
                        
                        try (PreparedStatement salesStmt = getCachedPreparedStatement(insertSales);
                             PreparedStatement orderStmt = getCachedPreparedStatement(insertOrder)) {
                            
                            String currentTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
                            
                            // إضافة عناصر المبيعات
                            for (OrderItem item : orderTable.getItems()) {
                                items += item.getName() + ",";
                                
                                // تحديث بيانات المبيعات في الذاكرة
                                salesData.put(item.getName(), salesData.getOrDefault(item.getName(), 0) + 1);
                                
                                // إضافة إلى batch
                                salesStmt.setString(1, item.getName());
                                salesStmt.setInt(2, 1);
                                salesStmt.setString(3, currentTime);
                                salesStmt.setInt(4, orderCounter);
                                salesStmt.addBatch();
                            }
                            
                            // تنفيذ batch المبيعات
                            salesStmt.executeBatch();
                            
                            // حفظ الطلب
                            orderStmt.setInt(1, orderCounter);
                            orderStmt.setString(2, currentTime);
                            orderStmt.setString(3, items);
                            orderStmt.setDouble(4, total);
                            orderStmt.executeUpdate();
                            
                            connection.commit();
                        }
                        
                        // فتح درج الفلوس وطباعة الفاتورة
                        Platform.runLater(() -> {
                            openCashDrawer();
                            printInvoice();
                            showAlert("نجاح", "تم إنهاء الطلب رقم " + orderCounter + " بنجاح. المجموع: " + total + " ج.م");
                            
                            // تحديث واجهة المستخدم
                            orderCounter++;
                            orderNumberLabel.setText(String.valueOf(orderCounter));
                            clearOrder();
                        });
                        
                    } catch (SQLException e) {
                        connection.rollback();
                        throw e;
                    } finally {
                        connection.setAutoCommit(true);
                    }
                }
                return null;
            }
            
            @Override
            protected void failed() {
                Platform.runLater(() -> {
                    System.out.println("❌ خطأ في حفظ الطلب: " + getException().getMessage());
                    showAlert("خطأ", "تعذر حفظ الطلب في قاعدة البيانات");
                });
            }
        };
        
        executorService.submit(checkoutTask);
    }

    private void openCashDrawer() {
        try {
            // محاكاة فتح درج الفلوس (يمكن تعديله للتحكم بدرج فلوس حقيقي)
            System.out.println("💰 فتح درج الفلوس...");

            // في نظام حقيقي، هذا الكود سيرسل إشارة إلى درج الفلوس المتصل بالطابعة
            // String openDrawerCommand = new String(new byte[]{27, 112, 0, 60, 120});
            // outputStream.write(openDrawerCommand.getBytes());

            showAlert("درج الفلوس", "تم فتح درج الفلوس بنجاح");

        } catch (Exception e) {
            System.out.println("❌ خطأ في فتح درج الفلوس: " + e.getMessage());
            showAlert("تحذير", "تعذر فتح درج الفلوس، يرجى فتحه يدوياً");
        }
    }

    private void printInvoice() {
        if (orderTable.getItems().isEmpty()) {
            showAlert("تحذير", "لا توجد عناصر في الطلب للطباعة");
            return;
        }

        try {
            // إنشاء محتوى الفاتورة
            StringBuilder invoiceContent = new StringBuilder();

            // رأس الفاتورة
            invoiceContent.append("==================================================\n");
            invoiceContent.append("                 LAVA BURGER\n");
            invoiceContent.append("              مطعم لافا برجر\n");
            invoiceContent.append("==================================================\n");
            invoiceContent.append(String.format("رقم الفاتورة: #%d\n", orderCounter));
            invoiceContent.append(String.format("التاريخ: %s\n", LocalDate.now()));
            invoiceContent.append(String.format("الوقت: %s\n", LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))));
            invoiceContent.append("==================================================\n");
            invoiceContent.append("المنتج               الكمية   السعر   الإجمالي\n");
            invoiceContent.append("--------------------------------------------------\n");

            // تفاصيل الطلب
            for (OrderItem item : orderTable.getItems()) {
                String name = item.getName();
                if (name.length() > 20) {
                    name = name.substring(0, 17) + "...";
                }
                invoiceContent.append(String.format("%-20s   %2d    %6.2f   %7.2f\n",
                        name, 1, item.getPrice(), item.getPrice()));
            }

            // الحسابات النهائية
            invoiceContent.append("--------------------------------------------------\n");
            invoiceContent.append(String.format("المجموع: %.2f ج.م\n", total));
            invoiceContent.append("==================================================\n");
            invoiceContent.append("           شكراً لزيارتكم ونتمنى لكم وجبة شهية\n");
            invoiceContent.append("         هاتف: 01091092988 - 01091092989\n");
            invoiceContent.append("==================================================\n");

            // طباعة الفاتورة (يمكن تعديلها للطباعة على طابعة حقيقية)
            System.out.println(invoiceContent.toString());

            // حفظ الفاتورة كملف نصي
            saveInvoiceToFile(invoiceContent.toString());

        } catch (Exception e) {
            showAlert("خطأ", "تعذر طباعة الفاتورة: " + e.getMessage());
        }
    }

    private void saveInvoiceToFile(String content) {
        try {
            String fileName = "invoice_" + orderCounter + "_" +
                    LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".txt";
            java.nio.file.Files.write(
                    java.nio.file.Paths.get(fileName),
                    content.getBytes("UTF-8")
            );
            System.out.println("تم حفظ الفاتورة في: " + fileName);
        } catch (Exception e) {
            System.out.println("❌ خطأ في حفظ الفاتورة: " + e.getMessage());
        }
    }

    private Pane createReportsPage() {
        VBox reportsPane = new VBox(20);
        reportsPane.setPadding(new Insets(20));
        reportsPane.setStyle("-fx-background-color: white; -fx-border-color: #ddd; -fx-border-radius: 5;");

        Label title = new Label("التقارير والإحصائيات");
        title.setFont(Font.font("Arial", FontWeight.BOLD, 20));
        title.setStyle("-fx-underline: true;");

        // تبويب للتقارير
        TabPane tabPane = new TabPane();

        // تبويب تقارير اليوم مع lazy loading
        Tab dailyTab = new Tab("مبيعات اليوم");
        dailyTab.setClosable(false);
        dailyTab.setContent(createLoadingIndicator());
        
        // تحميل محتوى التبويب عند الحاجة
        dailyTab.setOnSelectionChanged(event -> {
            if (dailyTab.isSelected() && dailyTab.getContent() instanceof ProgressIndicator) {
                loadDailyReportsAsync(dailyTab);
            }
        });

        // تبويب التقارير حسب الفترة مع lazy loading
        Tab periodTab = new Tab("التقارير حسب الفترة");
        periodTab.setClosable(false);
        periodTab.setContent(createLoadingIndicator());
        
        periodTab.setOnSelectionChanged(event -> {
            if (periodTab.isSelected() && periodTab.getContent() instanceof ProgressIndicator) {
                loadPeriodReportsAsync(periodTab);
            }
        });

        tabPane.getTabs().addAll(dailyTab, periodTab);

        reportsPane.getChildren().addAll(title, tabPane);
        return reportsPane;
    }

    private Pane createLoadingIndicator() {
        VBox loadingPane = new VBox(20);
        loadingPane.setAlignment(Pos.CENTER);
        loadingPane.setPadding(new Insets(50));
        
        ProgressIndicator progress = new ProgressIndicator();
        progress.setPrefSize(50, 50);
        
        Label loadingLabel = new Label("جاري التحميل...");
        loadingLabel.setFont(Font.font("Arial", 14));
        
        loadingPane.getChildren().addAll(progress, loadingLabel);
        return loadingPane;
    }

    private void loadDailyReportsAsync(Tab tab) {
        Task<Pane> loadTask = new Task<Pane>() {
            @Override
            protected Pane call() throws Exception {
                // انتظار حتى يتم تحميل البيانات
                while (!dataInitialized) {
                    Thread.sleep(100);
                }
                return createDailyReportsPage();
            }
            
            @Override
            protected void succeeded() {
                Platform.runLater(() -> tab.setContent(getValue()));
            }
            
            @Override
            protected void failed() {
                Platform.runLater(() -> {
                    VBox errorPane = new VBox(10);
                    errorPane.setAlignment(Pos.CENTER);
                    errorPane.getChildren().add(new Label("خطأ في تحميل التقرير"));
                    tab.setContent(errorPane);
                });
            }
        };
        
        executorService.submit(loadTask);
    }

    private void loadPeriodReportsAsync(Tab tab) {
        Task<Pane> loadTask = new Task<Pane>() {
            @Override
            protected Pane call() throws Exception {
                return createPeriodReportsPage();
            }
            
            @Override
            protected void succeeded() {
                Platform.runLater(() -> tab.setContent(getValue()));
            }
            
            @Override
            protected void failed() {
                Platform.runLater(() -> {
                    VBox errorPane = new VBox(10);
                    errorPane.setAlignment(Pos.CENTER);
                    errorPane.getChildren().add(new Label("خطأ في تحميل التقرير"));
                    tab.setContent(errorPane);
                });
            }
        };
        
        executorService.submit(loadTask);
    }

    private Pane createDailyReportsPage() {
        VBox dailyPane = new VBox(20);
        dailyPane.setPadding(new Insets(20));
        dailyPane.setStyle("-fx-background-color: white; -fx-border-color: #ddd; -fx-border-radius: 5;");

        // مخطط المبيعات
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("المنتجات");

        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("الكمية المباعة");

        BarChart<String, Number> barChart = new BarChart<>(xAxis, yAxis);
        barChart.setTitle("مبيعات اليوم");
        barChart.setPrefHeight(400);

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("المنتجات");

        for (String item : salesData.keySet()) {
            if (salesData.get(item) > 0) {
                series.getData().add(new XYChart.Data<>(item, salesData.get(item)));
            }
        }

        barChart.getData().add(series);

        // جدول المبيعات مع تحسينات الأداء
        TableView<SalesReport> salesTable = new TableView<>();
        salesTable.setPrefHeight(200);
        salesTable.setFixedCellSize(25);
        salesTable.setEditable(false);

        TableColumn<SalesReport, String> itemCol = new TableColumn<>("المنتج");
        itemCol.setCellValueFactory(new PropertyValueFactory<>("itemName"));
        itemCol.setSortable(false);

        TableColumn<SalesReport, Integer> qtyCol = new TableColumn<>("الكمية");
        qtyCol.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        qtyCol.setSortable(false);

        TableColumn<SalesReport, Double> revenueCol = new TableColumn<>("الإيرادات");
        revenueCol.setCellValueFactory(new PropertyValueFactory<>("revenue"));
        revenueCol.setSortable(false);

        // تنسيق عمود الإيرادات لعرض العملة
        revenueCol.setCellFactory(column -> new TableCell<SalesReport, Double>() {
            @Override
            protected void updateItem(Double revenue, boolean empty) {
                super.updateItem(revenue, empty);
                if (empty || revenue == null) {
                    setText(null);
                } else {
                    setText(String.format("%.2f ج.م", revenue));
                }
            }
        });

        salesTable.getColumns().addAll(itemCol, qtyCol, revenueCol);

        ObservableList<SalesReport> salesDataList = FXCollections.observableArrayList();
        for (String item : salesData.keySet()) {
            if (salesData.get(item) > 0) {
                double revenue = salesData.get(item) * getItemPrice(item);
                salesDataList.add(new SalesReport(item, salesData.get(item), revenue));
            }
        }

        salesTable.setItems(salesDataList);

        dailyPane.getChildren().addAll(barChart, salesTable);
        return dailyPane;
    }

    private Pane createPeriodReportsPage() {
        VBox reportLayout = new VBox(15);
        reportLayout.setPadding(new Insets(20));
        reportLayout.setStyle("-fx-background-color: white; -fx-border-color: #ddd; -fx-border-radius: 5;");

        Label title = new Label("📊 التقارير حسب الفترة");
        title.setFont(Font.font("Arial", FontWeight.BOLD, 22));

        // DatePickers
        HBox dateBox = new HBox(10);
        dateBox.setAlignment(Pos.CENTER_LEFT);

        DatePicker fromDate = new DatePicker(LocalDate.now().minusDays(7));
        DatePicker toDate = new DatePicker(LocalDate.now());

        dateBox.getChildren().addAll(new Label("من:"), fromDate, new Label("إلى:"), toDate);

        Button loadReportBtn = new Button("عرض التقرير");
        loadReportBtn.setStyle("-fx-background-color: #5cb85c; -fx-text-fill: white;");

        TableView<SalesRecord> reportTable = new TableView<>();
        reportTable.setPrefHeight(350);

        // أعمدة الجدول
        TableColumn<SalesRecord, Integer> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(new PropertyValueFactory<>("id"));
        idCol.setPrefWidth(50);

        TableColumn<SalesRecord, String> itemCol = new TableColumn<>("الصنف");
        itemCol.setCellValueFactory(new PropertyValueFactory<>("itemName"));
        itemCol.setPrefWidth(250);

        TableColumn<SalesRecord, Integer> qtyCol = new TableColumn<>("الكمية");
        qtyCol.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        qtyCol.setPrefWidth(80);

        TableColumn<SalesRecord, Double> priceCol = new TableColumn<>("الإجمالي");
        priceCol.setCellValueFactory(new PropertyValueFactory<>("price"));
        priceCol.setPrefWidth(100);

        // تنسيق عمود الإجمالي لعرض العملة
        priceCol.setCellFactory(column -> new TableCell<SalesRecord, Double>() {
            @Override
            protected void updateItem(Double price, boolean empty) {
                super.updateItem(price, empty);
                if (empty || price == null) {
                    setText(null);
                } else {
                    setText(String.format("%.2f ج.م", price));
                }
            }
        });

        reportTable.getColumns().addAll(idCol, itemCol, qtyCol, priceCol);

        // Label لعرض إجمالي المبيعات
        Label totalSalesLabel = new Label("إجمالي المبيعات: 0.00 ج.م");
        totalSalesLabel.setFont(Font.font("Arial", FontWeight.BOLD, 16));
        totalSalesLabel.setStyle("-fx-text-fill: #d9534f;");

        // تحميل التقرير
        loadReportBtn.setOnAction(e -> {
            LocalDate start = fromDate.getValue();
            LocalDate end = toDate.getValue();

            if (start != null && end != null) {
                if (!start.isAfter(end)) {
                    ObservableList<SalesRecord> reportData = loadSalesReportRange(start, end);
                    reportTable.setItems(reportData);

                    // حساب وعرض الإجمالي
                    double totalRevenue = reportData.stream()
                            .filter(record -> !record.getItemName().equals("الإجمالي"))
                            .mapToDouble(SalesRecord::getPrice)
                            .sum();

                    totalSalesLabel.setText(String.format("إجمالي المبيعات: %.2f ج.م", totalRevenue));
                } else {
                    showAlert("خطأ", "تاريخ البداية يجب أن يكون قبل تاريخ النهاية");
                }
            } else {
                showAlert("خطأ", "يرجى اختيار تاريخ البداية والنهاية");
            }
        });

        reportLayout.getChildren().addAll(title, dateBox, loadReportBtn, reportTable, totalSalesLabel);
        return reportLayout;
    }

    private ObservableList<SalesRecord> loadSalesReportRange(LocalDate start, LocalDate end) {
        ObservableList<SalesRecord> reportData = FXCollections.observableArrayList();

        try {
            if (connection != null && !connection.isClosed()) {
                String query = "SELECT s.id, s.item_name, s.quantity, s.sale_date " +
                        "FROM sales s WHERE date(s.sale_date) BETWEEN ? AND ? " +
                        "ORDER BY s.sale_date";

                PreparedStatement pstmt = connection.prepareStatement(query);
                pstmt.setString(1, start.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
                pstmt.setString(2, end.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));

                ResultSet rs = pstmt.executeQuery();
                int counter = 1;
                double totalRevenue = 0.0;

                while (rs.next()) {
                    String itemName = rs.getString("item_name");
                    int quantity = rs.getInt("quantity");
                    double price = calculateItemPrice(itemName);
                    double totalPrice = price * quantity;
                    totalRevenue += totalPrice;

                    reportData.add(new SalesRecord(
                            counter++,
                            itemName + " (x" + quantity + ")",
                            quantity,
                            totalPrice
                    ));
                }

                // إضافة صف الإجمالي
                reportData.add(new SalesRecord(
                        counter,
                        "الإجمالي",
                        0,
                        totalRevenue
                ));
            }
        } catch (SQLException e) {
            System.out.println("❌ خطأ في تحميل تقرير المبيعات: " + e.getMessage());
            showAlert("خطأ", "تعذر تحميل تقرير المبيعات");
        }

        return reportData;
    }

    private double calculateItemPrice(String itemName) {
        // البحث عن السعر المناسب حسب اسم الصنف والحجم
        for (String menuItem : menuPrices.keySet()) {
            if (itemName.contains(menuItem)) {
                Double[] prices = menuPrices.get(menuItem);
                if (itemName.contains("تريبل") && prices.length > 2) {
                    return prices[2];
                } else if (itemName.contains("دبل") && prices.length > 1) {
                    return prices[1];
                } else if (prices.length > 0) {
                    return prices[0];
                }
            }
        }
        return 0.0;
    }

    private double getItemPrice(String itemName) {
        for (String item : menuPrices.keySet()) {
            if (itemName.contains(item)) {
                if (itemName.contains("سنجل")) return menuPrices.get(item)[0];
                if (itemName.contains("دبل")) return menuPrices.get(item)[1];
                if (itemName.contains("تريبل")) return menuPrices.get(item)[2];
            }
        }
        return 0;
    }

    private Pane createInventoryPage() {
        VBox inventoryPane = new VBox(20);
        inventoryPane.setPadding(new Insets(20));
        inventoryPane.setStyle("-fx-background-color: white; -fx-border-color: #ddd; -fx-border-radius: 5;");

        Label title = new Label("إدارة المخزون");
        title.setFont(Font.font("Arial", FontWeight.BOLD, 20));
        title.setStyle("-fx-underline: true;");

        // جدول المخزون
        TableView<InventoryItem> inventoryTable = new TableView<>();
        inventoryTable.setPrefHeight(400);

        TableColumn<InventoryItem, String> itemCol = new TableColumn<>("الصنف");
        itemCol.setCellValueFactory(new PropertyValueFactory<>("name"));
        itemCol.setPrefWidth(200);

        TableColumn<InventoryItem, Integer> qtyCol = new TableColumn<>("الكمية المتاحة");
        qtyCol.setCellValueFactory(new PropertyValueFactory<>("stock"));
        qtyCol.setPrefWidth(150);

        TableColumn<InventoryItem, String> statusCol = new TableColumn<>("الحالة");
        statusCol.setCellValueFactory(new PropertyValueFactory<>("status"));
        statusCol.setPrefWidth(150);

        inventoryTable.getColumns().addAll(itemCol, qtyCol, statusCol);

        // تحديث بيانات المخزون
        ObservableList<InventoryItem> inventoryData = FXCollections.observableArrayList();
        int id = 1;
        for (String item : inventory.keySet()) {
            int quantity = inventory.get(item);
            String status = quantity > 20 ? "متوفر" : (quantity > 0 ? "منخفض" : "نفذ");
            inventoryData.add(new InventoryItem(id++, item, quantity, status));
        }

        inventoryTable.setItems(inventoryData);

        // أزرار إدارة المخزون
        HBox inventoryButtons = new HBox(10);
        Button refreshButton = new Button("تحديث");
        refreshButton.setStyle("-fx-background-color: #5bc0de; -fx-text-fill: white;");
        refreshButton.setOnAction(e -> refreshInventory());

        Button addButton = new Button("إضافة صنف");
        addButton.setStyle("-fx-background-color: #5cb85c; -fx-text-fill: white;");
        addButton.setOnAction(e -> addInventoryItem());

        Button updateButton = new Button("تعديل الكمية");
        updateButton.setStyle("-fx-background-color: #f0ad4e; -fx-text-fill: white;");
        updateButton.setOnAction(e -> updateInventoryItem());

        inventoryButtons.getChildren().addAll(refreshButton, addButton, updateButton);
        inventoryPane.getChildren().addAll(title, inventoryTable, inventoryButtons);

        return inventoryPane;
    }

    private void refreshInventory() {
        loadInventoryFromDB();
        showAlert("معلومات", "تم تحديث بيانات المخزون");
    }

    private void addInventoryItem() {
        // إنشاء نموذج لإضافة صنف جديد
        Dialog<Map<String, String>> dialog = new Dialog<>();
        dialog.setTitle("إضافة صنف جديد");
        dialog.setHeaderText("يرجى إدخال بيانات الصنف الجديد");

        //设置按钮类型
        ButtonType addButtonType = new ButtonType("إضافة", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(addButtonType, ButtonType.CANCEL);

        // إنشاء الحقول
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20, 150, 10, 10));

        TextField nameField = new TextField();
        nameField.setPromptText("اسم الصنف");

        TextField quantityField = new TextField();
        quantityField.setPromptText("الكمية");

        TextField thresholdField = new TextField();
        thresholdField.setPromptText("الحد الأدنى");

        TextField unitField = new TextField();
        unitField.setPromptText("الوحدة");

        grid.add(new Label("اسم الصنف:"), 0, 0);
        grid.add(nameField, 1, 0);
        grid.add(new Label("الكمية:"), 0, 1);
        grid.add(quantityField, 1, 1);
        grid.add(new Label("الحد الأدنى:"), 0, 2);
        grid.add(thresholdField, 1, 2);
        grid.add(new Label("الوحدة:"), 0, 3);
        grid.add(unitField, 1, 3);

        dialog.getDialogPane().setContent(grid);

        // تحويل النتيجة
        dialog.setResultConverter(dialogButton -> {
            if (dialogButton == addButtonType) {
                Map<String, String> result = new HashMap<>();
                result.put("name", nameField.getText());
                result.put("quantity", quantityField.getText());
                result.put("threshold", thresholdField.getText());
                result.put("unit", unitField.getText());
                return result;
            }
            return null;
        });

        // معالجة النتيجة
        dialog.showAndWait().ifPresent(result -> {
            try {
                String name = result.get("name");
                int quantity = Integer.parseInt(result.get("quantity"));
                int threshold = Integer.parseInt(result.get("threshold"));
                String unit = result.get("unit");

                if (connection != null && !connection.isClosed()) {
                    String sql = "INSERT INTO inventory (item_name, quantity, threshold, unit) VALUES (?, ?, ?, ?)";
                    PreparedStatement pstmt = connection.prepareStatement(sql);
                    pstmt.setString(1, name);
                    pstmt.setInt(2, quantity);
                    pstmt.setInt(3, threshold);
                    pstmt.setString(4, unit);
                    pstmt.executeUpdate();

                    inventory.put(name, quantity);
                    showAlert("نجاح", "تم إضافة الصنف بنجاح");
                    refreshInventory();
                }
            } catch (NumberFormatException e) {
                showAlert("خطأ", "يرجى إدخال أرقام صحيحة في حقلي الكمية والحد الأدنى");
            } catch (SQLException e) {
                showAlert("خطأ", "تعذر إضافة الصنف: " + e.getMessage());
            }
        });
    }

    private void updateInventoryItem() {
        showAlert("معلومات", "سيتم تطوير هذه الميزة في الإصدارات القادمة");
    }

    private Pane createSettingsPage() {
        VBox settingsPane = new VBox(20);
        settingsPane.setPadding(new Insets(20));
        settingsPane.setStyle("-fx-background-color: white; -fx-border-color: #ddd; -fx-border-radius: 5;");

        Label title = new Label("الإعدادات");
        title.setFont(Font.font("Arial", FontWeight.BOLD, 20));
        title.setStyle("-fx-underline: true;");

        // إعدادات النظام
        VBox systemSettings = new VBox(10);
        systemSettings.setStyle("-fx-border-color: #eee; -fx-border-radius: 5; -fx-padding: 10;");

        Label systemTitle = new Label("إعدادات النظام");
        systemTitle.setFont(Font.font("Arial", FontWeight.BOLD, 16));

        CheckBox soundCheckBox = new CheckBox("تشغيل أصوات النظام");
        soundCheckBox.setSelected(true);

        CheckBox notificationsCheckBox = new CheckBox("تمكين الإشعارات");
        notificationsCheckBox.setSelected(true);

        systemSettings.getChildren().addAll(systemTitle, soundCheckBox, notificationsCheckBox);

        settingsPane.getChildren().addAll(title, systemSettings);
        return settingsPane;
    }

    private void updateTime() {
        // تحديث الوقت كل دقيقة
        Timeline timeline = new Timeline(new KeyFrame(Duration.minutes(1), event -> {
            timeLabel.setText(LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
        }));
        timeline.setCycleCount(Timeline.INDEFINITE);
        timeline.play();
    }

    private void showAlert(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    @Override
    public void stop() {
        // تنظيف الموارد عند إغلاق التطبيق
        try {
            if (connection != null && !connection.isClosed()) {
                // إغلاق prepared statements
                for (PreparedStatement stmt : preparedStatementCache.values()) {
                    if (stmt != null && !stmt.isClosed()) {
                        stmt.close();
                    }
                }
                preparedStatementCache.clear();
                
                connection.close();
                System.out.println("✅ تم إغلاق اتصال قاعدة البيانات");
            }
        } catch (SQLException e) {
            System.err.println("❌ خطأ في إغلاق قاعدة البيانات: " + e.getMessage());
        }
        
        // إغلاق thread pool
        executorService.shutdown();
        System.out.println("✅ تم إغلاق thread pool");
    }

    public static void main(String[] args) {
        launch(args);
    }
}