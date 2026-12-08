package com.redstack_bazaar.Merge_and_Prey.repository;

import com.redstack_bazaar.Merge_and_Prey.Entities.Invoice;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@Transactional
class InvoiceRepositoryTest {

	@Autowired
	private InvoiceRepository invoiceRepository;

	@PersistenceContext
	private EntityManager entityManager;

	@Test
	void saveAndReloadPreservesThreeDecimalOmrAmounts() {
		Invoice invoice = new Invoice(
				UUID.randomUUID(),
				UUID.randomUUID(),
				"INV-2026-0003",
				new BigDecimal("1.234"),
				new BigDecimal("0.505"),
				new BigDecimal("0.087"),
				new BigDecimal("1.826"),
				"invoices/INV-2026-0003.txt",
				Instant.parse("2026-12-08T08:00:00Z")
		);

		Invoice saved = invoiceRepository.saveAndFlush(invoice);
		entityManager.clear();

		Invoice reloaded = invoiceRepository.findById(saved.getId()).orElseThrow();

		assertEquals(0, new BigDecimal("1.234").compareTo(reloaded.getSubtotal()));
		assertEquals(0, new BigDecimal("0.505").compareTo(reloaded.getFees()));
		assertEquals(0, new BigDecimal("0.087").compareTo(reloaded.getVat()));
		assertEquals(0, new BigDecimal("1.826").compareTo(reloaded.getTotal()));
	}
}
