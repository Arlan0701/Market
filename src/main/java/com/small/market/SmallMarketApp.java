package com.small.market;

// [ИМПОРТЫ] Подключаем готовые инструменты Java и Spring
// ВАЖНО: ДЛЯ JAVA 21 И SPRING BOOT 3 ИСПОЛЬЗУЕМ JAKARTA (раньше было javax)
import jakarta.persistence.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.stereotype.Service;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Optional;

// ================= [КЛАССЫ-СУЩНОСТИ] (Entities / Таблицы) =================

// @Entity - говорит Spring'у превратить этот класс в таблицу "products"
@Entity
@Table(name = "products")
class Product {
    // @Id - это Главный Ключ (Primary Key)
    // @GeneratedValue - База сама придумывает ID (1, 2, 3...)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    String name;
    Double price;
    Integer stock;

    // [КОНСТРУКТОР] Пустой. Обязателен для JPA (чтобы база могла создать объект)
    public Product() {}

    // [КОНСТРУКТОР] С параметрами. Нужен программисту для быстрого создания товара
    public Product(String name, Double price, Integer stock) {
        this.name = name;
        this.price = price;
        this.stock = stock;
    }
}

@Entity
@Table(name = "sales")
class Sale {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    String productName;
    Double price;
    Integer quantity;
    Double total;
    Boolean isRefunded = false; // По умолчанию возврат = false

    // [КОНСТРУКТОР] Пустой (для JPA)
    public Sale() {}

    // [КОНСТРУКТОР] Для создания записи о продаже
    public Sale(String productName, Double price, Integer quantity, Double total) {
        this.productName = productName;
        this.price = price;
        this.quantity = quantity;
        this.total = total;
    }
}

// ================= [РЕПОЗИТОРИИ] (Связь с базой данных) =================

// @Repository - Это интерфейсы. Spring сам напишет SQL-запросы (save, findById) за нас.
@Repository
interface ProductRepository extends JpaRepository<Product, Long> {}

@Repository
interface SaleRepository extends JpaRepository<Sale, Long> {}

// ================= [СЕРВИС] (Бизнес-логика) =================

// @Service - Здесь происходят все расчеты
@Service
class MarketService {
    // @Autowired - Автоматически подключает (внедряет) репозитории
    @Autowired ProductRepository productRepo;
    @Autowired SaleRepository saleRepo;

    // [МЕТОД] Хэширование пароля (защита). Превращает "admin" в набор символов SHA-256.
    public String hashPassword(String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encodedhash = digest.digest(password.getBytes());
            StringBuilder hexString = new StringBuilder(2 * encodedhash.length);
            for (byte b : encodedhash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("Error", e);
        }
    }

    // [МЕТОД] Создание начальных данных, если база пустая
    public void initData() {
        if (productRepo.count() == 0) { // Если товаров 0
            productRepo.save(new Product("Сүт (Small)", 450.0, 100));
            productRepo.save(new Product("Нан", 120.0, 500));
            productRepo.save(new Product("Алма (кг)", 600.0, 50));
            productRepo.save(new Product("Кола 2л", 750.0, 200));
        }
    }

    // [МЕТОД] Получить список всех товаров для таблицы
    public List<Product> getAllProducts() { return productRepo.findAll(); }
    
    // [МЕТОД] Логика покупки товара
    public String buyProduct(Long productId, Integer quantity) {
        // [TRY-CATCH] Блок обработки ошибок (чтобы программа не упала)
        try {
            // Optional - "коробка", в которой может быть товар, а может быть пусто
            Optional<Product> pOpt = productRepo.findById(productId);
            
            if (pOpt.isPresent()) { // Если товар найден
                Product p = pOpt.get();
                if (p.stock >= quantity) { // Если на складе хватает
                    p.stock -= quantity;   // Уменьшаем количество
                    productRepo.save(p);   // Сохраняем в базу
                    
                    Double total = p.price * quantity;
                    // Создаем запись о продаже
                    Sale sale = new Sale(p.name, p.price, quantity, total);
                    saleRepo.save(sale);
                    
                    return "ЧЕК №" + sale.id + "\nТауар: " + p.name + "\nСаны: " + quantity + "\nБағасы: " + p.price + "\nЖалпы: " + total + " тг\nСаудаңызға рахмет!";
                } else {
                    return "Қате: Қоймада тауар жеткіліксіз! Қалдық: " + p.stock;
                }
            } else {
                return "Қате: Тауар ID табылмады!";
            }
        } catch (Exception e) {
            e.printStackTrace(); // Вывод ошибки в консоль для программиста
            return "Жүйелік қате!";
        }
    }

    // [МЕТОД] Возврат последней покупки
    public String refundLastSale() {
        try {
            List<Sale> sales = saleRepo.findAll();
            if (sales.isEmpty()) return "Тарих бос.";
            
            // Берем последний элемент списка
            Sale lastSale = sales.get(sales.size() - 1);
            
            if (lastSale.isRefunded) return "Қайтарылып қойған.";
            
            lastSale.isRefunded = true; // Помечаем как возврат
            saleRepo.save(lastSale);
            return "Қайтарылды: " + lastSale.productName + " (" + lastSale.total + " тг)";
        } catch (Exception e) {
            return "Қате шықты.";
        }
    }
}

// ================= [GUI / ИНТЕРФЕЙС] (Окно программы) =================

// Наследуемся от JFrame (стандартное окно Java Swing)
class MainFrame extends JFrame {
    private static final long serialVersionUID = 1L;
	private MarketService service;
    private JTextArea checkArea;
    private JTable productTable;
    private DefaultTableModel tableModel;

    // [КОНСТРУКТОР] Здесь мы строим окно, добавляем кнопки и цвета
    public MainFrame(MarketService service) {
        this.service = service;
        setTitle("Small Supermarket (Java 21)");
        setSize(900, 600);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE); // Закрыть программу при нажатии крестика
        setLayout(new BorderLayout()); // Разметка окна по зонам (Север, Центр, Восток)

        // Окно ввода пароля
        String pass = JOptionPane.showInputDialog(this, "Пароль (admin):");
        // Хэш пароля "admin"
        String correctHash = "8c6976e5b5410415bde908bd4dee15dfb167a9c873fc4bb8a81f6f2ab448a918";
        
        // Проверка пароля
        if (pass == null || !service.hashPassword(pass).equals(correctHash)) {
            JOptionPane.showMessageDialog(this, "Қате пароль!");
            System.exit(0); // Выход, если пароль неверный
        }

        // --- Верхняя панель (Зеленая шапка) ---
        JPanel topPanel = new JPanel();
        topPanel.setBackground(new Color(0, 153, 51));
        JLabel title = new JLabel("SMALL SUPERMARKET");
        title.setForeground(Color.WHITE);
        title.setFont(new Font("Arial", Font.BOLD, 20));
        topPanel.add(title);
        add(topPanel, BorderLayout.NORTH);

        // --- Таблица (Центр) ---
        String[] columns = {"ID", "Тауар", "Баға", "Қалдық"};
        tableModel = new DefaultTableModel(columns, 0);
        productTable = new JTable(tableModel);
        productTable.setRowHeight(25);
        refreshTable(); // Загрузить данные в таблицу
        add(new JScrollPane(productTable), BorderLayout.CENTER);

        // --- Правая панель (Кнопки) ---
        JPanel rightPanel = new JPanel();
        rightPanel.setLayout(new BoxLayout(rightPanel, BoxLayout.Y_AXIS));
        rightPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        
        JTextField idField = new JTextField();
        JTextField qtyField = new JTextField();
        JButton buyBtn = new JButton("САТЫП АЛУ");
        JButton refundBtn = new JButton("ҚАЙТАРУ");
        JButton refreshBtn = new JButton("ЖАҢАРТУ");
        
        checkArea = new JTextArea(10, 20);
        checkArea.setEditable(false); // Запрет на редактирование чека вручную
        checkArea.setBorder(BorderFactory.createTitledBorder("ЧЕК"));

        // Добавление элементов на панель
        rightPanel.add(new JLabel("ID:")); rightPanel.add(idField);
        rightPanel.add(new JLabel("Саны:")); rightPanel.add(qtyField);
        rightPanel.add(Box.createVerticalStrut(10)); // Отступ
        rightPanel.add(buyBtn);
        rightPanel.add(Box.createVerticalStrut(10));
        rightPanel.add(refundBtn);
        rightPanel.add(Box.createVerticalStrut(10));
        rightPanel.add(refreshBtn);
        rightPanel.add(Box.createVerticalStrut(10));
        rightPanel.add(new JScrollPane(checkArea));

        add(rightPanel, BorderLayout.EAST);

        // --- Слушатели кнопок (Действия) ---
        
        // Кнопка Купить
        buyBtn.addActionListener(e -> {
            // [TRY-CATCH] Если пользователь введет буквы вместо цифр
            try {
                Long id = Long.parseLong(idField.getText());      // Превращаем текст в Long
                Integer qty = Integer.parseInt(qtyField.getText()); // Превращаем текст в Integer
                String res = service.buyProduct(id, qty); // Вызываем логику покупки
                checkArea.setText(res);
                
                // Если покупка успешна (чек начинается со слова ЧЕК)
                if(res.startsWith("ЧЕК")) {
                     idField.setText("");
                     qtyField.setText("");
                     refreshTable(); // Обновляем таблицу
                }
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Қате деректер!"); // Сообщение об ошибке
            }
        });

        // Кнопка Возврат
        refundBtn.addActionListener(e -> {
            checkArea.setText(service.refundLastSale());
            refreshTable();
        });
        
        // Кнопка Обновить
        refreshBtn.addActionListener(e -> refreshTable());
    }

    // [МЕТОД] Обновление данных в таблице
    private void refreshTable() {
        tableModel.setRowCount(0); // Стираем старые данные
        List<Product> products = service.getAllProducts(); // Берем свежие из базы
        for (Product p : products) {
            tableModel.addRow(new Object[]{p.id, p.name, p.price, p.stock}); // Рисуем
        }
    }
}

// ================= [MAIN] (Главный класс запуска) =================

@SpringBootApplication
public class SmallMarketApp implements CommandLineRunner {
    @Autowired private MarketService service;

    public static void main(String[] args) {
        SpringApplicationBuilder builder = new SpringApplicationBuilder(SmallMarketApp.class);
        // ВАЖНО: Разрешаем рисовать окна (по умолчанию Spring отключает графику)
        builder.headless(false); 
        builder.run(args);
    }

    // Метод run выполняется сразу после старта Spring'а
    @Override
    public void run(String... args) {
        service.initData(); // Заполняем базу
        // Запускаем окно в безопасном потоке Swing
        SwingUtilities.invokeLater(() -> new MainFrame(service).setVisible(true));
    }
}