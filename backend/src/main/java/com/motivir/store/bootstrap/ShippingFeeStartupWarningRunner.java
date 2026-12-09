package com.motivir.store.bootstrap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Warns at startup in production when placeholder 0.00 shipping fees have not been configured.
 */
@Component
public class ShippingFeeStartupWarningRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ShippingFeeStartupWarningRunner.class);

    private final Environment environment;
    private final JdbcTemplate jdbcTemplate;

    public ShippingFeeStartupWarningRunner(Environment environment, JdbcTemplate jdbcTemplate) {
        this.environment = environment;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!environment.acceptsProfiles(Profiles.of("prod"))) {
            return;
        }
        Integer zeroFeeStates = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM shipping_fees WHERE fee = 0.00", Integer.class);
        if (zeroFeeStates != null && zeroFeeStates > 0) {
            log.warn(
                    "{} state(s) in shipping_fees still have placeholder fee 0.00. Update shipping_fees before accepting live orders.",
                    zeroFeeStates);
        }
    }
}

