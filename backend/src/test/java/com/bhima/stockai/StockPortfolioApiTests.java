package com.bhima.stockai;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class StockPortfolioApiTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void healthAndRecommendationsWorkWithoutAuth() throws Exception {
        mockMvc.perform(get("/api/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/api/stocks/recommendations?market=US&limit=4"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(4))
            .andExpect(jsonPath("$[0].symbol").isNotEmpty());
    }

    @Test
    void registerLoginAndExecuteTradeFlow() throws Exception {
        String otpReqBody = objectMapper.writeValueAsString(Map.of("email", "trader.test@bhima.ai"));
        MvcResult otpRes = mockMvc.perform(post("/api/auth/send-otp")
                .contentType(MediaType.APPLICATION_JSON)
                .content(otpReqBody))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.devOtp").isNotEmpty())
            .andReturn();
        String devOtp = objectMapper.readTree(otpRes.getResponse().getContentAsString()).get("devOtp").asText();

        String badOtpBody = objectMapper.writeValueAsString(Map.of(
            "fullName", "Test Trader",
            "email", "trader.test@bhima.ai",
            "password", "Secret@123",
            "otp", "0000",
            "riskTolerance", "MODERATE"
        ));
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(badOtpBody))
            .andExpect(status().isBadRequest());

        String registerBody = objectMapper.writeValueAsString(Map.of(
            "fullName", "Test Trader",
            "email", "trader.test@bhima.ai",
            "password", "Secret@123",
            "otp", devOtp,
            "riskTolerance", "MODERATE"
        ));

        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registerBody))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andReturn();

        JsonNode regJson = objectMapper.readTree(regResult.getResponse().getContentAsString());
        String token = regJson.get("token").asText();

        MvcResult portfoliosRes = mockMvc.perform(get("/api/portfolios")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].name").value("Primary AI Portfolio"))
            .andReturn();

        long portfolioId = objectMapper.readTree(portfoliosRes.getResponse().getContentAsString())
            .get(0).get("id").asLong();

        mockMvc.perform(get("/api/portfolios/" + portfolioId + "/analytics")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalAccountValue").value(25000.0));

        String buyBody = objectMapper.writeValueAsString(Map.of(
            "symbol", "AAPL",
            "tradeType", "BUY",
            "quantity", 2,
            "price", 220.00
        ));

        mockMvc.perform(post("/api/portfolios/" + portfolioId + "/trade")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(buyBody))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalInvested").value(440.0))
            .andExpect(jsonPath("$.holdingAnalytics[0].symbol").value("AAPL"));

        mockMvc.perform(get("/api/transactions?portfolioId=" + portfolioId)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].symbol").value("AAPL"))
            .andExpect(jsonPath("$[0].tradeType").value("BUY"));

        MvcResult resetOtpRes = mockMvc.perform(post("/api/auth/forgot-password/send-otp")
                .contentType(MediaType.APPLICATION_JSON)
                .content(otpReqBody))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.devOtp").isNotEmpty())
            .andReturn();
        String resetOtp = objectMapper.readTree(resetOtpRes.getResponse().getContentAsString()).get("devOtp").asText();

        mockMvc.perform(post("/api/auth/forgot-password/reset")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", "trader.test@bhima.ai",
                    "otp", resetOtp,
                    "newPassword", "NewSecret@456"
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").isNotEmpty());

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", "trader.test@bhima.ai",
                    "password", "Secret@123"
                ))))
            .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", "trader.test@bhima.ai",
                    "password", "NewSecret@456"
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty());
    }
}
