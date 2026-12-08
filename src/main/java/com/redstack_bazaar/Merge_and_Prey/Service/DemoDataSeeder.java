package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceLineItem;
import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Entities.CustomerOrder;
import com.redstack_bazaar.Merge_and_Prey.Entities.OrderItem;
import com.redstack_bazaar.Merge_and_Prey.Entities.Product;
import com.redstack_bazaar.Merge_and_Prey.Entities.ScanRecord;
import com.redstack_bazaar.Merge_and_Prey.Entities.VendorProfile;
import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Category;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.enums.VendorStatus;
import com.redstack_bazaar.Merge_and_Prey.repository.AppUserRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.CustomerOrderRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.ProductRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.ScanRecordRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.VendorProfileRepository;
import com.redstack_bazaar.Merge_and_Prey.scanner.SequenceDecoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Creates demo data on startup so every feature can be shown: one user per role, three vendors,
 * five products per category, some orders with invoices and some scans.
 * Each part is only created when it is missing, so restarting never adds duplicates
 * and records edited after seeding are kept.
 */
@Service
public class DemoDataSeeder {

	private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

	static final String STAFF_EMAIL = "demo.staff@redstack.om";
	static final String CUSTOMER_EMAIL = "demo.customer@redstack.om";
	static final String VENDOR1_EMAIL = "demo.vendor1@redstack.om";
	static final String VENDOR2_EMAIL = "demo.vendor2@redstack.om";
	static final String VENDOR3_EMAIL = "demo.vendor3@redstack.om";

	private static final String[] DEMO_SCANS = {"aa", "abbcc", "dz_a_aazzaaa", "abcdabcdab"};

	private final AppUserRepository appUserRepository;
	private final VendorProfileRepository vendorProfileRepository;
	private final ProductRepository productRepository;
	private final CustomerOrderRepository customerOrderRepository;
	private final ScanRecordRepository scanRecordRepository;
	private final InvoiceService invoiceService;
	private final SequenceDecoder sequenceDecoder;
	private final PasswordEncoder passwordEncoder;
	private final String adminEmail;
	private final String adminPassword;
	private final String demoPassword;

	// Injects the repositories, the teammates' services and the credentials from the environment
	public DemoDataSeeder(
			AppUserRepository appUserRepository,
			VendorProfileRepository vendorProfileRepository,
			ProductRepository productRepository,
			CustomerOrderRepository customerOrderRepository,
			ScanRecordRepository scanRecordRepository,
			InvoiceService invoiceService,
			SequenceDecoder sequenceDecoder,
			PasswordEncoder passwordEncoder,
			@Value("${app.seed.admin-email:}") String adminEmail,
			@Value("${app.seed.admin-password:}") String adminPassword,
			@Value("${app.seed.demo-password:}") String demoPassword) {
		this.appUserRepository = appUserRepository;
		this.vendorProfileRepository = vendorProfileRepository;
		this.productRepository = productRepository;
		this.customerOrderRepository = customerOrderRepository;
		this.scanRecordRepository = scanRecordRepository;
		this.invoiceService = invoiceService;
		this.sequenceDecoder = sequenceDecoder;
		this.passwordEncoder = passwordEncoder;
		this.adminEmail = adminEmail;
		this.adminPassword = adminPassword;
		this.demoPassword = demoPassword;
	}

	// Seeds everything in dependency order: accounts, vendor shops, products, orders, scans
	@Transactional
	public void seed() {
		List<String> missing = missingSettings();
		if (!missing.isEmpty()) {
			log.warn("Demo data was not created. Set these environment variables in .env: {}", String.join(", ", missing));
			return;
		}

		AppUser admin = ensureUser("Store Admin", adminEmail, adminPassword, Role.ADMIN);
		ensureUser("Demo Staff", STAFF_EMAIL, demoPassword, Role.STAFF);
		AppUser customer = ensureUser("Demo Customer", CUSTOMER_EMAIL, demoPassword, Role.CUSTOMER);

		VendorProfile clothesShop = ensureVendor("Muscat Threads Owner", VENDOR1_EMAIL, "Muscat Threads", VendorStatus.APPROVED);
		VendorProfile techShop = ensureVendor("Gadget Souq Owner", VENDOR2_EMAIL, "Gadget Souq", VendorStatus.APPROVED);
		ensureVendor("Nizwa Crafts Owner", VENDOR3_EMAIL, "Nizwa Crafts", VendorStatus.PENDING);

		List<Product> products = seedProducts(clothesShop, techShop);
		seedOrders(customer, products);
		seedScans();

		log.info("Demo data ready (admin {})", admin.getEmail());
	}

	// Lists the environment variables that are missing, by name
	List<String> missingSettings() {
		List<String> missing = new ArrayList<>();
		if (isBlank(adminEmail)) {
			missing.add("ADMIN_EMAIL");
		}
		if (isBlank(adminPassword)) {
			missing.add("ADMIN_PASSWORD");
		}
		if (isBlank(demoPassword)) {
			missing.add("DEMO_PASSWORD");
		}
		return missing;
	}

	// Returns the user with this email, creating it with a BCrypt hash when it does not exist
	private AppUser ensureUser(String fullName, String email, String rawPassword, Role role) {
		String normalized = AppUser.normalizeEmail(email);
		return appUserRepository.findByEmail(normalized).orElseGet(() -> {
			AppUser user = appUserRepository.save(new AppUser(
					fullName, normalized, passwordEncoder.encode(rawPassword), role, AuthProvider.LOCAL, true));
			log.info("Created demo {} account {}", role, normalized);
			return user;
		});
	}

	// Returns the vendor shop for this email, creating the user and the shop when missing
	private VendorProfile ensureVendor(String fullName, String email, String shopName, VendorStatus status) {
		AppUser user = ensureUser(fullName, email, demoPassword, Role.VENDOR);
		return vendorProfileRepository.findByUser_Id(user.getId()).orElseGet(() -> {
			VendorProfile profile = new VendorProfile(shopName, user);
			profile.setStatus(status);
			log.info("Created demo vendor shop {} ({})", shopName, status);
			return vendorProfileRepository.save(profile);
		});
	}

	// Creates 5 products per category when the product table is empty
	private List<Product> seedProducts(VendorProfile clothesShop, VendorProfile techShop) {
		if (productRepository.count() > 0) {
			log.info("Products already exist, skipping demo products");
			return List.of();
		}
		List<Product> products = new ArrayList<>();

		products.add(clothes("Cotton dishdasha", "8.500", 25, "L", clothesShop));
		products.add(clothes("Embroidered kuma cap", "4.250", 40, "M", clothesShop));
		products.add(clothes("Linen shirt", "6.900", 3, "XL", clothesShop));
		products.add(clothes("Kids abaya", "7.750", 12, "XS", clothesShop));
		products.add(clothes("Wool shawl", "11.000", 8, "XXL", clothesShop));

		products.add(electronics("Wireless earbuds", "18.500", 30, 12, techShop));
		products.add(electronics("Smartphone charger", "5.200", 60, 6, techShop));
		products.add(electronics("Bluetooth speaker", "22.000", 4, 12, techShop));
		products.add(electronics("Laptop stand", "9.800", 15, 3, techShop));
		products.add(electronics("Smart watch", "45.000", 7, 24, techShop));

		products.add(furniture("Oak coffee table", "65.000", 5, "Oak", clothesShop));
		products.add(furniture("Majlis floor cushion", "14.500", 20, "Cotton", clothesShop));
		products.add(furniture("Rattan chair", "32.000", 2, "Rattan", clothesShop));
		products.add(furniture("Bookshelf", "48.000", 6, "Pine", clothesShop));
		products.add(furniture("Bedside lamp table", "19.900", 9, "Walnut", clothesShop));

		products.add(toys("Building blocks", "6.500", 35, 6, techShop));
		products.add(toys("Remote control car", "15.000", 10, 8, techShop));
		products.add(toys("Wooden puzzle", "3.900", 1, 3, techShop));
		products.add(toys("Plush camel", "4.800", 22, 0, techShop));
		products.add(toys("Science kit", "12.500", 14, 10, techShop));

		List<Product> saved = productRepository.saveAll(products);
		log.info("Created {} demo products", saved.size());
		return saved;
	}

	// Creates two demo orders with invoices when there are no orders yet
	private void seedOrders(AppUser customer, List<Product> products) {
		if (customerOrderRepository.count() > 0) {
			log.info("Orders already exist, skipping demo orders");
			return;
		}
		if (products.isEmpty()) {
			log.info("No new demo products to order, skipping demo orders");
			return;
		}
		createOrder(customer, List.of(products.get(0), products.get(5)), List.of(2, 1));
		createOrder(customer, List.of(products.get(10), products.get(15), products.get(6)), List.of(1, 3, 2));
	}

	// Saves one order with its items, lowers the stock and creates the invoice
	private void createOrder(AppUser customer, List<Product> products, List<Integer> quantities) {
		CustomerOrder order = new CustomerOrder(customer);
		List<InvoiceLineItem> lines = new ArrayList<>();
		for (int i = 0; i < products.size(); i++) {
			Product product = products.get(i);
			int quantity = quantities.get(i);
			order.addItem(new OrderItem(quantity, product.getPrice(), product));
			product.setStock(product.getStock() - quantity);
			lines.add(new InvoiceLineItem(product.getName(), product.getCategory().name(), quantity, product.getPrice()));
		}
		CustomerOrder saved = customerOrderRepository.saveAndFlush(order);
		invoiceService.generateInvoiceForOrder(saved, lines);
		log.info("Created demo order {} with {} items", saved.getId(), lines.size());
	}

	// Creates a few scan records, decoded with the real barcode decoder, when there are none yet
	private void seedScans() {
		if (scanRecordRepository.count() > 0) {
			log.info("Scans already exist, skipping demo scans");
			return;
		}
		for (String input : DEMO_SCANS) {
			ScanRecord scan = new ScanRecord();
			scan.setSourceIp("127.0.0.1");
			scan.setInput(input);
			scan.setOutput(sequenceDecoder.decode(input).toString());
			scanRecordRepository.save(scan);
		}
		log.info("Created {} demo scans", DEMO_SCANS.length);
	}

	// Builds a clothes product with its size
	private Product clothes(String name, String price, int stock, String size, VendorProfile vendor) {
		Product product = new Product(name, new BigDecimal(price), stock, Category.CLOTHES, vendor);
		product.setSize(size);
		return product;
	}

	// Builds an electronics product with its warranty
	private Product electronics(String name, String price, int stock, int warrantyMonths, VendorProfile vendor) {
		Product product = new Product(name, new BigDecimal(price), stock, Category.ELECTRONICS, vendor);
		product.setWarrantyMonths(warrantyMonths);
		return product;
	}

	// Builds a furniture product with its material
	private Product furniture(String name, String price, int stock, String material, VendorProfile vendor) {
		Product product = new Product(name, new BigDecimal(price), stock, Category.FURNITURE, vendor);
		product.setMaterial(material);
		return product;
	}

	// Builds a toy product with its minimum age
	private Product toys(String name, String price, int stock, int minAge, VendorProfile vendor) {
		Product product = new Product(name, new BigDecimal(price), stock, Category.TOYS, vendor);
		product.setMinAge(minAge);
		return product;
	}

	// Checks for a null or blank setting
	private static boolean isBlank(String value) {
		return value == null || value.isBlank();
	}
}
