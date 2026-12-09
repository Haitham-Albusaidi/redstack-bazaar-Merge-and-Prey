package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.GenerateInvoiceRequest;
import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Entities.CustomerOrder;
import com.redstack_bazaar.Merge_and_Prey.Entities.Product;
import com.redstack_bazaar.Merge_and_Prey.Entities.ScanRecord;
import com.redstack_bazaar.Merge_and_Prey.Entities.VendorProfile;
import com.redstack_bazaar.Merge_and_Prey.enums.Category;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.enums.VendorStatus;
import com.redstack_bazaar.Merge_and_Prey.repository.AppUserRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.CustomerOrderRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.ProductRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.ScanRecordRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.VendorProfileRepository;
import com.redstack_bazaar.Merge_and_Prey.scanner.BarcodeSequenceDecoder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.util.ReflectionTestUtils.setField;

class DemoDataSeederTest {

	private AppUserRepository appUserRepository;
	private VendorProfileRepository vendorProfileRepository;
	private ProductRepository productRepository;
	private CustomerOrderRepository customerOrderRepository;
	private ScanRecordRepository scanRecordRepository;
	private InvoiceService invoiceService;
	private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

	private final Map<String, AppUser> usersByEmail = new HashMap<>();
	private final Map<UUID, VendorProfile> shopsByUser = new HashMap<>();
	private final List<Product> productTable = new ArrayList<>();
	private final List<CustomerOrder> orderTable = new ArrayList<>();

	// Mocks the repositories with small in-memory maps so the seeder can look up what it saved
	@BeforeEach
	void setUp() {
		appUserRepository = mock(AppUserRepository.class);
		vendorProfileRepository = mock(VendorProfileRepository.class);
		productRepository = mock(ProductRepository.class);
		customerOrderRepository = mock(CustomerOrderRepository.class);
		scanRecordRepository = mock(ScanRecordRepository.class);
		invoiceService = mock(InvoiceService.class);

		when(appUserRepository.findByEmail(any())).thenAnswer(inv -> Optional.ofNullable(usersByEmail.get(inv.<String>getArgument(0))));
		when(appUserRepository.save(any(AppUser.class))).thenAnswer(inv -> {
			AppUser user = inv.getArgument(0);
			user.setId(UUID.randomUUID());
			usersByEmail.put(user.getEmail(), user);
			return user;
		});
		when(vendorProfileRepository.findByUser_Id(any())).thenAnswer(inv -> Optional.ofNullable(shopsByUser.get(inv.<UUID>getArgument(0))));
		when(vendorProfileRepository.save(any(VendorProfile.class))).thenAnswer(inv -> {
			VendorProfile profile = inv.getArgument(0);
			profile.setId(UUID.randomUUID());
			shopsByUser.put(profile.getUser().getId(), profile);
			return profile;
		});
		when(productRepository.findAll()).thenAnswer(inv -> new ArrayList<>(productTable));
		when(productRepository.saveAll(anyList())).thenAnswer(inv -> {
			List<Product> saved = new ArrayList<>(inv.<List<Product>>getArgument(0));
			productTable.addAll(saved);
			return saved;
		});
		when(customerOrderRepository.count()).thenAnswer(inv -> (long) orderTable.size());
		when(customerOrderRepository.saveAndFlush(any(CustomerOrder.class))).thenAnswer(inv -> {
			CustomerOrder order = inv.getArgument(0);
			if (order.getId() == null) {
				ReflectionTestUtils.setField(order, "id", UUID.randomUUID());
			}
			orderTable.add(order);
			return order;
		});
	}

	private DemoDataSeeder seeder(String adminEmail, String adminPassword, String demoPassword) {
		DemoDataSeeder seeder = new DemoDataSeeder();
		setField(seeder, "appUserRepository", appUserRepository);
		setField(seeder, "vendorProfileRepository", vendorProfileRepository);
		setField(seeder, "productRepository", productRepository);
		setField(seeder, "customerOrderRepository", customerOrderRepository);
		setField(seeder, "scanRecordRepository", scanRecordRepository);
		setField(seeder, "invoiceService", invoiceService);
		setField(seeder, "sequenceDecoder", new BarcodeSequenceDecoder());
		setField(seeder, "passwordEncoder", passwordEncoder);
		setField(seeder, "adminEmail", adminEmail);
		setField(seeder, "adminPassword", adminPassword);
		setField(seeder, "demoPassword", demoPassword);
		return seeder;
	}

	@Test
	void emptyDatabaseGetsUsersVendorsProductsOrdersAndScans() {
		seeder("Admin@RedStack.om", "admin-secret", "demo-secret").seed();

		assertEquals(6, usersByEmail.size());
		assertEquals(Role.ADMIN, usersByEmail.get("admin@redstack.om").getRole());
		assertEquals(Role.STAFF, usersByEmail.get(DemoDataSeeder.STAFF_EMAIL).getRole());
		assertEquals(Role.CUSTOMER, usersByEmail.get(DemoDataSeeder.CUSTOMER_EMAIL).getRole());
		assertTrue(passwordEncoder.matches("admin-secret", usersByEmail.get("admin@redstack.om").getPasswordHash()));
		assertTrue(passwordEncoder.matches("demo-secret", usersByEmail.get(DemoDataSeeder.STAFF_EMAIL).getPasswordHash()));

		assertEquals(3, shopsByUser.size());
		assertEquals(1, shopsByUser.values().stream().filter(s -> s.getStatus() == VendorStatus.PENDING).count());

		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<Product>> products = ArgumentCaptor.forClass(List.class);
		verify(productRepository).saveAll(products.capture());
		Map<Category, Long> perCategory = products.getValue().stream()
				.collect(Collectors.groupingBy(Product::getCategory, Collectors.counting()));
		assertEquals(4, perCategory.size());
		perCategory.values().forEach(count -> assertEquals(5L, count));

		verify(customerOrderRepository, times(2)).saveAndFlush(any(CustomerOrder.class));
		verify(invoiceService, times(2)).generateInvoiceForOrder(any(GenerateInvoiceRequest.class));

		ArgumentCaptor<ScanRecord> scans = ArgumentCaptor.forClass(ScanRecord.class);
		verify(scanRecordRepository, times(4)).save(scans.capture());
		assertEquals("[2, 6]", scans.getAllValues().get(1).getOutput());
	}

	@Test
	void secondRunAddsNothingAndKeepsStock() {
		DemoDataSeeder seeder = seeder("admin@redstack.om", "admin-secret", "demo-secret");
		seeder.seed();
		Map<String, Integer> stockAfterFirstRun = stockByName();

		when(scanRecordRepository.count()).thenReturn(4L);
		seeder.seed();

		verify(appUserRepository, times(6)).save(any(AppUser.class));
		verify(vendorProfileRepository, times(3)).save(any(VendorProfile.class));
		verify(productRepository, times(1)).saveAll(anyList());
		verify(customerOrderRepository, times(2)).saveAndFlush(any(CustomerOrder.class));
		verify(scanRecordRepository, times(4)).save(any(ScanRecord.class));
		assertEquals(20, productTable.size());
		assertEquals(stockAfterFirstRun, stockByName());
	}

	@Test
	void ordersAreSeededWhenProductsAlreadyExist() {
		DemoDataSeeder seeder = seeder("admin@redstack.om", "admin-secret", "demo-secret");
		orderTable.add(mock(CustomerOrder.class));
		seeder.seed();
		assertEquals(20, productTable.size());
		assertEquals(25, stockByName().get("Cotton dishdasha"));

		orderTable.clear();
		seeder.seed();

		verify(productRepository, times(1)).saveAll(anyList());
		assertEquals(20, productTable.size());
		assertEquals(2, orderTable.size());
		assertEquals(23, stockByName().get("Cotton dishdasha"));
		assertEquals(32, stockByName().get("Building blocks"));
		assertEquals(productTable.get(0), orderTable.get(0).getItems().get(0).getProduct());

		seeder.seed();

		assertEquals(2, orderTable.size());
		assertEquals(23, stockByName().get("Cotton dishdasha"));
	}

	@Test
	void onlyMissingDemoProductsAreCreated() {
		DemoDataSeeder seeder = seeder("admin@redstack.om", "admin-secret", "demo-secret");
		seeder.seed();
		productTable.removeIf(p -> p.getName().equals("Smart watch"));

		seeder.seed();

		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<Product>> saved = ArgumentCaptor.forClass(List.class);
		verify(productRepository, times(2)).saveAll(saved.capture());
		assertEquals(1, saved.getAllValues().get(1).size());
		assertEquals("Smart watch", saved.getAllValues().get(1).get(0).getName());
		assertEquals(20, productTable.size());
	}

	@Test
	void missingSettingsAreNamedAndNothingIsSeeded() {
		DemoDataSeeder seeder = seeder("", null, "demo-secret");

		assertEquals(List.of("ADMIN_EMAIL", "ADMIN_PASSWORD"), seeder.missingSettings());

		seeder.seed();

		verify(appUserRepository, never()).save(any());
		verify(productRepository, never()).saveAll(anyList());
	}

	// Maps each stored product name to its current stock
	private Map<String, Integer> stockByName() {
		return productTable.stream().collect(Collectors.toMap(Product::getName, Product::getStock));
	}
}
