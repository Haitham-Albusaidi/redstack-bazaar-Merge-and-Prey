package com.redstack_bazaar.Merge_and_Prey.Config;

import com.redstack_bazaar.Merge_and_Prey.Service.DemoDataSeeder;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Runs the demo data seeder once the app has started.
 * Turn it off with SEED_DEMO_DATA=false.
 */
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DemoDataRunner implements CommandLineRunner {

	private final DemoDataSeeder demoDataSeeder;

	// Injects the seeder
	public DemoDataRunner(DemoDataSeeder demoDataSeeder) {
		this.demoDataSeeder = demoDataSeeder;
	}

	// Seeds the demo data on startup
	@Override
	public void run(String... args) {
		demoDataSeeder.seed();
	}
}
