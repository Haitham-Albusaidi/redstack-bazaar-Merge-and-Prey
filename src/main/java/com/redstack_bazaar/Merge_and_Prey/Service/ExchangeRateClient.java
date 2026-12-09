package com.redstack_bazaar.Merge_and_Prey.Service;

import kong.unirest.core.Unirest;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class ExchangeRateClient {
    private static final String OMR_RATES_URL =
            "https://open.er-api.com/v6/latest/OMR";

    public ExchangeRateClient() {
        Unirest.config()
                .connectTimeout(2_000)
                .requestTimeout(3_000);
    }

    public BigDecimal getRateFromOmr(String currency) {
        var response = Unirest.get(OMR_RATES_URL).asString();

        if (response.getStatus() < 200 || response.getStatus() >= 300) {
            throw new IllegalStateException("Exchange provider returned an error");
        }

        String body = response.getBody();
        if (body == null) {
            throw new IllegalStateException("Exchange provider returned no response");
        }

        String ratePattern = "\"" + Pattern.quote(currency)
                + "\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)";
        Matcher matcher = Pattern.compile(ratePattern).matcher(body);

        if (!matcher.find()) {
            throw new IllegalStateException(
                    "Exchange rate missing for " + currency);
        }

        BigDecimal rate = new BigDecimal(matcher.group(1));
        if (rate.signum() <= 0) {
            throw new IllegalStateException(
                    "Invalid exchange rate for " + currency);
        }

        return rate;
    }
}