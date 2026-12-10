package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.OrderItemRequest;
import com.redstack_bazaar.Merge_and_Prey.DTO.PlaceOrderRequest;
import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Entities.CustomerOrder;
import com.redstack_bazaar.Merge_and_Prey.Entities.Invoice;
import com.redstack_bazaar.Merge_and_Prey.Entities.Product;
import com.redstack_bazaar.Merge_and_Prey.Entities.VendorProfile;
import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Category;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.repository.AppUserRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.CustomerOrderRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.InvoiceRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.ProductRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.VendorProfileRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Verifies that only one simultaneous checkout can buy the final unit.
@SpringBootTest
class LastItemCheckoutConcurrencyTest {

	@Autowired
	private OrderService orderService;

	@Autowired
	private AppUserRepository appUserRepository;

	@Autowired
	private VendorProfileRepository vendorProfileRepository;

	@Autowired
	private ProductRepository productRepository;

	@Autowired
	private CustomerOrderRepository customerOrderRepository;

	@Autowired
	private InvoiceRepository invoiceRepository;

	@Autowired
	private InvoiceService invoiceService;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private PlatformTransactionManager transactionManager;

	@PersistenceContext
	private EntityManager entityManager;

	private UUID customerOneId;
	private UUID customerTwoId;
	private UUID vendorId;
	private UUID vendorProfileId;
	private UUID productId;

	@BeforeEach
	void createFixture() {
		String suffix = UUID.randomUUID().toString();
		customerOneId = appUserRepository.saveAndFlush(new AppUser(
				"Concurrency Customer One",
				"concurrency-customer-one-" + suffix + "@redstack.om",
				passwordEncoder.encode("Concurrency-test-123"),
				Role.CUSTOMER,
				AuthProvider.LOCAL,
				true)).getId();

		customerTwoId = appUserRepository.saveAndFlush(new AppUser(
				"Concurrency Customer Two",
				"concurrency-customer-two-" + suffix + "@redstack.om",
				passwordEncoder.encode("Concurrency-test-123"),
				Role.CUSTOMER,
				AuthProvider.LOCAL,
				true)).getId();

		AppUser vendor = appUserRepository.saveAndFlush(new AppUser(
				"Concurrency Vendor",
				"concurrency-vendor-" + suffix + "@redstack.om",
				passwordEncoder.encode("Concurrency-test-123"),
				Role.VENDOR,
				AuthProvider.LOCAL,
				true));
		vendorId = vendor.getId();

		VendorProfile vendorProfile = vendorProfileRepository.saveAndFlush(
				new VendorProfile("Concurrency Test Shop", vendor));
		vendorProfileId = vendorProfile.getId();

		Product product = new Product(
				"One unit concurrency product",
				new BigDecimal("12.500"),
				1,
				Category.ELECTRONICS,
				vendorProfile);
		product.setWarrantyMonths(12);
		productId = productRepository.saveAndFlush(product).getId();
	}

	@Test
	void twoSimultaneousCheckoutsAllowOnlyOnePurchase() throws Exception {
		CountDownLatch bothThreadsReady = new CountDownLatch(2);
		CountDownLatch releaseThreads = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(2);

		try {
			Future<CheckoutResult> firstCheckout = executor.submit(
					() -> runCheckout(customerOneId, bothThreadsReady, releaseThreads));
			Future<CheckoutResult> secondCheckout = executor.submit(
					() -> runCheckout(customerTwoId, bothThreadsReady, releaseThreads));

			// Wait until both threads are ready so they enter checkout close together.
			assertTrue(bothThreadsReady.await(10, TimeUnit.SECONDS));
			releaseThreads.countDown();

			CheckoutResult firstResult = firstCheckout.get(30, TimeUnit.SECONDS);
			CheckoutResult secondResult = secondCheckout.get(30, TimeUnit.SECONDS);

			int successfulCheckouts = 0;
			int conflictCheckouts = 0;
			if (firstResult == CheckoutResult.SUCCESS) {
				successfulCheckouts++;
			} else {
				conflictCheckouts++;
			}
			if (secondResult == CheckoutResult.SUCCESS) {
				successfulCheckouts++;
			} else {
				conflictCheckouts++;
			}

			assertEquals(1, successfulCheckouts);
			assertEquals(1, conflictCheckouts);
			assertFinalDatabaseState();
		} finally {
			releaseThreads.countDown();
			executor.shutdownNow();
		}
	}

	private CheckoutResult runCheckout(
			UUID customerId,
			CountDownLatch bothThreadsReady,
			CountDownLatch releaseThreads) throws Exception {
		bothThreadsReady.countDown();
		if (!releaseThreads.await(10, TimeUnit.SECONDS)) {
			throw new IllegalStateException("Timed out waiting to start concurrent checkout");
		}

		try {
			PlaceOrderRequest request = new PlaceOrderRequest(
					List.of(new OrderItemRequest(productId, 1)));
			orderService.placeOrder(customerId, Role.CUSTOMER, request);
			return CheckoutResult.SUCCESS;
		} catch (OrderService.InsufficientStockException exception) {
			return CheckoutResult.CONFLICT;
		}
	}

	private void assertFinalDatabaseState() {
		TransactionTemplate verificationTransaction = new TransactionTemplate(transactionManager);
		verificationTransaction.executeWithoutResult(transactionStatus -> {
			assertEquals(0, productRepository.findById(productId).orElseThrow().getStock());

			Long orderCount = entityManager.createQuery(
							"SELECT COUNT(checkoutOrder) FROM CustomerOrder checkoutOrder "
									+ "WHERE checkoutOrder.customer.id IN :customerIds",
							Long.class)
					.setParameter("customerIds", List.of(customerOneId, customerTwoId))
					.getSingleResult();
			assertEquals(1L, orderCount);

			Long purchaseLineCount = entityManager.createQuery(
							"SELECT COUNT(item) FROM OrderItem item "
									+ "WHERE item.product.id = :productId",
							Long.class)
					.setParameter("productId", productId)
					.getSingleResult();
			assertEquals(1L, purchaseLineCount);

			Long invoiceCount = entityManager.createQuery(
							"SELECT COUNT(invoice) FROM Invoice invoice "
									+ "WHERE invoice.order.customer.id IN :customerIds",
							Long.class)
					.setParameter("customerIds", List.of(customerOneId, customerTwoId))
					.getSingleResult();
			assertEquals(1L, invoiceCount);
		});
	}

	@AfterEach
	void removeFixture() throws IOException {
		List<CustomerOrder> allFixtureOrders = new ArrayList<>();
		allFixtureOrders.addAll(customerOrderRepository.findAllByCustomerIdWithItems(customerOneId));
		allFixtureOrders.addAll(customerOrderRepository.findAllByCustomerIdWithItems(customerTwoId));

		for (CustomerOrder order : allFixtureOrders) {
			invoiceRepository.findByOrderId(order.getId()).ifPresent(invoice -> {
				try {
					Files.deleteIfExists(invoiceService.resolveSafePath(invoice.getFilePath()));
				} catch (IOException exception) {
					throw new RuntimeException("Failed to remove invoice file", exception);
				}
				invoiceRepository.delete(invoice);
			});
			customerOrderRepository.delete(order);
		}

		productRepository.deleteById(productId);
		vendorProfileRepository.deleteById(vendorProfileId);
		appUserRepository.deleteById(customerOneId);
		appUserRepository.deleteById(customerTwoId);
		appUserRepository.deleteById(vendorId);
	}

	private enum CheckoutResult {
		SUCCESS,
		CONFLICT
	}
}
