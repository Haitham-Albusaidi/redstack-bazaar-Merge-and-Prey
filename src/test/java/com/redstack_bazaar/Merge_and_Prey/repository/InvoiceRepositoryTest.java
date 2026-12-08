package com.redstack_bazaar.Merge_and_Prey.repository;

import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Entities.CustomerOrder;
import com.redstack_bazaar.Merge_and_Prey.Entities.Invoice;
import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@Transactional
class InvoiceRepositoryTest {

	@Autowired
	private InvoiceRepository invoiceRepository;

	@Autowired
	private AppUserRepository appUserRepository;

	@Autowired
	private CustomerOrderRepository customerOrderRepository;

	@PersistenceContext
	private EntityManager entityManager;

	@Test
	void saveAndReloadPreservesThreeDecimalOmrAmountsAndOrderLink() {
		AppUser customer = appUserRepository.saveAndFlush(new AppUser(
				"Test Customer",
				"invoice-test@example.com",
				"$2a$10$dummyhashvalue123456789012345678901234567890",
				Role.CUSTOMER,
				AuthProvider.LOCAL,
				true
		));
		CustomerOrder order = customerOrderRepository.saveAndFlush(new CustomerOrder(customer));

		Invoice invoice = new Invoice(
				order,
				"INV-2026-0003",
				new BigDecimal("1.234"),
				new BigDecimal("0.505"),
				new BigDecimal("0.087"),
				new BigDecimal("1.826"),
				"invoices/INV-2026-0003.txt",
				LocalDateTime.of(2026, 12, 8, 8, 0)
		);

		Invoice saved = invoiceRepository.saveAndFlush(invoice);
		entityManager.clear();

		Invoice reloaded = invoiceRepository.findByOrderId(order.getId()).orElseThrow();

		assertEquals(saved.getId(), reloaded.getId());
		assertEquals(order.getId(), reloaded.getOrder().getId());
		assertEquals(0, new BigDecimal("1.234").compareTo(reloaded.getSubtotal()));
		assertEquals(0, new BigDecimal("0.505").compareTo(reloaded.getFees()));
		assertEquals(0, new BigDecimal("0.087").compareTo(reloaded.getVat()));
		assertEquals(0, new BigDecimal("1.826").compareTo(reloaded.getTotal()));
	}
}
