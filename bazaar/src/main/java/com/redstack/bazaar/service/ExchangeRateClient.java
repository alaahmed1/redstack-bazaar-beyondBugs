package com.redstack.bazaar.service;

import kong.unirest.Unirest;
import kong.unirest.HttpResponse;
import kong.unirest.JsonNode;

import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;

@Service
public class ExchangeRateClient {

    private static final Logger logger =
            LoggerFactory.getLogger(ExchangeRateClient.class);

    private static final String API_URL =
            "https://open.er-api.com/v6/latest/OMR";

    // Get exchange rate from OMR
    public BigDecimal getExchangeRate(String currency) {

        if ("OMR".equalsIgnoreCase(currency)) {
            return BigDecimal.ONE;
        }

        try {
            HttpResponse<JsonNode> response = Unirest.get(API_URL)
                    .connectTimeout(3000)
                    .socketTimeout(3000)
                    .asJson();

            if (response.getStatus() == 200) {

                String rate = response.getBody()
                        .getObject()
                        .getJSONObject("rates")
                        .get(currency)
                        .toString();

                return new BigDecimal(rate);
            }

        } catch (Exception e) {
            logger.warn("Exchange rate lookup failed: {}", e.getMessage());
            return null;
        }

        logger.warn("Exchange rate API is unavailable");
        return null;
    }
}