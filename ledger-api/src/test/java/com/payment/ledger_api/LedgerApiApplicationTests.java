package com.payment.ledger_api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.jayway.jsonpath.JsonPath;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LedgerApiApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void contextLoads() {
	}

	@Test
	void createsBalancedTransferAndReturnsExistingTransactionForSameIdempotencyKey() throws Exception {
		createAccount("payer", "USD");
		createAccount("payee", "USD");

		String transfer = """
				{"sourceAccountReference":"payer","destinationAccountReference":"payee",
				 "amount":25.50,"currency":"USD","reference":"invoice-100"}
				""";

		MvcResult transferResult = mockMvc.perform(post("/api/v1/transfers")
					.header("Idempotency-Key", "transfer-100")
					.contentType(MediaType.APPLICATION_JSON)
					.content(transfer))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("COMPLETED"))
				.andReturn();
		String transactionId = JsonPath.read(transferResult.getResponse().getContentAsString(), "$.transactionId");

		mockMvc.perform(post("/api/v1/transfers")
					.header("Idempotency-Key", "transfer-100")
					.contentType(MediaType.APPLICATION_JSON)
					.content(transfer))
				.andExpect(status().isCreated());

		mockMvc.perform(get("/api/v1/accounts/payer/balance"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.balance").value(-25.50));
		mockMvc.perform(get("/api/v1/accounts/payee/balance"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.balance").value(25.50));
		mockMvc.perform(get("/api/v1/accounts/payer/entries"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].entryType").value("DEBIT"));

		mockMvc.perform(post("/api/v1/transactions/{transactionId}/reversals", transactionId)
					.header("Idempotency-Key", "reversal-100")
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"reference\":\"reversal-invoice-100\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.type").value("REVERSAL"));
		mockMvc.perform(get("/api/v1/accounts/payer/balance"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.balance").value(0));
	}

	private void createAccount(String reference, String currency) throws Exception {
		mockMvc.perform(post("/api/v1/accounts")
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"accountReference\":\"" + reference + "\",\"currency\":\"" + currency + "\"}"))
				.andExpect(status().isCreated());
	}

}
