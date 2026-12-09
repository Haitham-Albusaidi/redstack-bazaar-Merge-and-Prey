package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.GenerateInvoiceRequest;
import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceResponse;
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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doAnswer;

// Verifies checkout database changes roll back when invoice creation fails before commit.
@SpringBootTest
class OrderCheckoutRollbackTest {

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

	@MockitoSpyBean
	private InvoiceService invoiceService;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private PlatformTransactionManager transactionManager;

	@PersistenceContext
	private EntityManager entityManager;

	private UUID customerId;
	private UUID vendorId;
	private UUID vendorProfileId;
	private UUID productId;
	private String customerEmail;

	@BeforeEach
	void createFixture() {
		// Commit fixture rows before checkout so its rollback can be checked independently.
		String suffix = UUID.randomUUID().toString();
		customerEmail = "rollback-customer-" + suffix + "@redstack.om";
		AppUser customer = appUserRepository.saveAndFlush(new AppUser(
				"Rollback Customer",
				customerEmail,
				passwordEncoder.encode("Rollback-test-123"),
				Role.CUSTOMER,
				AuthProvider.LOCAL,
				true));
		customerId = customer.getId();

		AppUser vendor = appUserRepository.saveAndFlush(new AppUser(
				"Rollback Vendor",
				"rollback-vendor-" + suffix + "@redstack.om",
				passwordEncoder.encode("Rollback-test-123"),
				Role.VENDOR,
				AuthProvider.LOCAL,
				true));
		vendorId = vendor.getId();

		VendorProfile vendorProfile = vendorProfileRepository.saveAndFlush(new VendorProfile("Rollback Test Shop", vendor));
		vendorProfileId = vendorProfile.getId();

		Product product = new Product(
				"Rollback test product",
				new BigDecimal("12.500"),
				4,
				Category.ELECTRONICS,
				vendorProfile);
		product.setWarrantyMonths(12);
		productId = productRepository.saveAndFlush(product).getId();
	}

	@Test
	void failureAfterInvoiceFlushBeforeCommitRollsBackCheckoutWrites() {
		AtomicReference<UUID> orderId = new AtomicReference<>();
		AtomicReference<UUID> invoiceId = new AtomicReference<>();
		AtomicReference<String> invoiceFilePath = new AtomicReference<>();

		// Run the real invoice saveAndFlush, capture its IDs, then fail before checkout commits.
		doAnswer(invocation -> {
			InvoiceResponse createdInvoice = (InvoiceResponse) invocation.callRealMethod();
			GenerateInvoiceRequest invoiceRequest = invocation.getArgument(0);
			orderId.set(invoiceRequest.orderId());
			invoiceId.set(createdInvoice.id());
			invoiceFilePath.set(createdInvoice.filePath());
			throw new IllegalStateException("Injected failure after invoice insert");
		}).when(invoiceService).generateInvoiceForOrder(any(GenerateInvoiceRequest.class));

		PlaceOrderRequest request = new PlaceOrderRequest(List.of(new OrderItemRequest(productId, 2)));

		// Let the injected failure escape the service so Spring rolls back the transaction.
		assertThrows(IllegalStateException.class, () -> orderService.placeOrder(
				customerId,
				Role.CUSTOMER,
				request));

		assertNotNull(orderId.get());
		assertNotNull(invoiceId.get());
		assertNotNull(invoiceFilePath.get());
		// Verify the result in a new transaction, after the checkout transaction has ended.
		assertDatabaseWritesWereRolledBack(orderId.get(), invoiceId.get());
		assertFalse(Files.exists(invoiceService.resolveSafePath(invoiceFilePath.get())));
	}

	private void assertDatabaseWritesWereRolledBack(UUID orderId, UUID invoiceId) {
		TransactionTemplate verificationTransaction = new TransactionTemplate(transactionManager);
		verificationTransaction.executeWithoutResult(transactionStatus -> {
			// A failed checkout must leave inventory and all checkout records unchanged.
			assertEquals(4, productRepository.findById(productId).orElseThrow().getStock());
			assertTrue(customerOrderRepository.findById(orderId).isEmpty());
			assertTrue(invoiceRepository.findById(invoiceId).isEmpty());

			Long orderItemCount = entityManager.createQuery(
							"SELECT COUNT(item) FROM OrderItem item WHERE item.order.id = :orderId",
							Long.class)
					.setParameter("orderId", orderId)
					.getSingleResult();
			assertEquals(0L, orderItemCount);
		});
	}

	@AfterEach
	void removeFixture() throws IOException {
		// Clean up persisted rows and any invoice files even when an assertion fails.
		if (customerId != null) {
			List<CustomerOrder> orders = customerOrderRepository.findAllByCustomerIdWithItems(customerId);
			for (CustomerOrder order : orders) {
				Optional<Invoice> invoiceResult = invoiceRepository.findByOrderId(order.getId());
				if (invoiceResult.isPresent()) {
					Invoice invoice = invoiceResult.get();
					Files.deleteIfExists(invoiceService.resolveSafePath(invoice.getFilePath()));
					invoiceRepository.delete(invoice);
				}
				customerOrderRepository.delete(order);
			}
		}

		if (productId != null) {
			productRepository.deleteById(productId);
		}
		if (vendorProfileId != null) {
			vendorProfileRepository.deleteById(vendorProfileId);
		}
		if (customerId != null) {
			appUserRepository.deleteById(customerId);
		}
		if (vendorId != null) {
			appUserRepository.deleteById(vendorId);
		}
	}
}
