package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.GenerateInvoiceRequest;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Creates demo data on startup so every feature can be shown: one user per role, three vendors,
 * five products per category, some orders with invoices and some scans.
 * Each part is only created when it is missing, so restarting never adds duplicates
 * and records edited after seeding are kept. Demo products are matched by shop and name,
 * and the demo orders are created whenever the orders table is empty.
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

		List<Product> products = ensureProducts(clothesShop, techShop);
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

	// Returns the 20 demo products, reusing the ones that already exist (same shop and name) and creating the missing ones
	private List<Product> ensureProducts(VendorProfile clothesShop, VendorProfile techShop) {
		Map<String, Product> existing = new HashMap<>();
		for (Product product : productRepository.findAll()) {
			if (product.getVendor() != null) {
				existing.put(productKey(product.getVendor(), product.getName()), product);
			}
		}

		List<Product> fixtures = demoProducts(clothesShop, techShop);
		List<Product> missing = new ArrayList<>();
		for (Product fixture : fixtures) {
			if (!existing.containsKey(productKey(fixture.getVendor(), fixture.getName()))) {
				missing.add(fixture);
			}
		}
		if (!missing.isEmpty()) {
			for (Product saved : productRepository.saveAll(missing)) {
				existing.put(productKey(saved.getVendor(), saved.getName()), saved);
			}
			log.info("Created {} demo products", missing.size());
		}

		List<Product> products = new ArrayList<>();
		for (Product fixture : fixtures) {
			products.add(existing.get(productKey(fixture.getVendor(), fixture.getName())));
		}
		return products;
	}

	// Builds the demo product fixtures, 5 per category
	private List<Product> demoProducts(VendorProfile clothesShop, VendorProfile techShop) {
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
		return products;
	}

	// Builds the lookup key of a product: its shop id plus its name
	private static String productKey(VendorProfile vendor, String name) {
		return vendor.getId() + "|" + name;
	}

	// Creates the two demo orders with invoices when the orders table is empty, using the demo products by name
	private void seedOrders(AppUser customer, List<Product> products) {
		if (customerOrderRepository.count() > 0) {
			log.info("Orders already exist, skipping demo orders");
			return;
		}
		Map<String, Product> byName = new HashMap<>();
		for (Product product : products) {
			byName.put(product.getName(), product);
		}
		createOrder(customer, byName, new String[]{"Cotton dishdasha", "Wireless earbuds"}, new int[]{2, 1});
		createOrder(customer, byName, new String[]{"Oak coffee table", "Building blocks", "Smartphone charger"}, new int[]{1, 3, 2});
	}

	// Saves one order with its items, lowers the stock and creates the invoice; skips it when the stock is too low
	private CustomerOrder createOrder(AppUser customer, Map<String, Product> byName, String[] names, int[] quantities) {
		for (int i = 0; i < names.length; i++) {
			if (byName.get(names[i]).getStock() < quantities[i]) {
				log.warn("Not enough stock for demo product {}, skipping this demo order", names[i]);
				return null;
			}
		}
		CustomerOrder order = new CustomerOrder(customer);
		List<InvoiceLineItem> lines = new ArrayList<>();
		for (int i = 0; i < names.length; i++) {
			Product product = byName.get(names[i]);
			order.addItem(new OrderItem(quantities[i], product.getPrice(), product));
			product.setStock(product.getStock() - quantities[i]);
			lines.add(new InvoiceLineItem(product.getName(), product.getCategory(), quantities[i], product.getPrice()));
		}
		CustomerOrder saved = customerOrderRepository.saveAndFlush(order);
		invoiceService.generateInvoiceForOrder(new GenerateInvoiceRequest(saved.getId(), lines));
		log.info("Created demo order {} with {} items", saved.getId(), lines.size());
		return saved;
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
