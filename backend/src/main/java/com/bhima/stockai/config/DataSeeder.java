package com.bhima.stockai.config;

import com.bhima.stockai.model.Portfolio;
import com.bhima.stockai.model.PortfolioHolding;
import com.bhima.stockai.model.StockTransaction;
import com.bhima.stockai.model.UserAccount;
import com.bhima.stockai.repository.PortfolioHoldingRepository;
import com.bhima.stockai.repository.PortfolioRepository;
import com.bhima.stockai.repository.StockTransactionRepository;
import com.bhima.stockai.repository.UserAccountRepository;
import com.bhima.stockai.security.PasswordUtil;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class DataSeeder implements CommandLineRunner {

    private final UserAccountRepository userRepo;
    private final PortfolioRepository portfolioRepo;
    private final PortfolioHoldingRepository holdingRepo;
    private final StockTransactionRepository txRepo;

    public DataSeeder(
        UserAccountRepository userRepo,
        PortfolioRepository portfolioRepo,
        PortfolioHoldingRepository holdingRepo,
        StockTransactionRepository txRepo
    ) {
        this.userRepo = userRepo;
        this.portfolioRepo = portfolioRepo;
        this.holdingRepo = holdingRepo;
        this.txRepo = txRepo;
    }

    @Override
    public void run(String... args) {
        if (userRepo.count() > 0) {
            return;
        }

        UserAccount demo = new UserAccount();
        demo.setFullName("Bhima Investor");
        demo.setEmail("demo@bhima.ai");
        demo.setPasswordHash(PasswordUtil.hash("Demo@1234"));
        demo.setRiskTolerance("MODERATE");
        demo.setCashBalance(new BigDecimal("14250.00"));
        demo = userRepo.save(demo);

        Portfolio core = new Portfolio();
        core.setUser(demo);
        core.setName("Core AI Growth Portfolio");
        core.setDescription("Balanced technology, financials, and AI semiconductor holdings");
        core.setTargetRisk("MODERATE");
        core = portfolioRepo.save(core);

        List<PortfolioHolding> holdings = List.of(
            holding(core, "AAPL", "Apple Inc.", "Technology", "15", "208.40"),
            holding(core, "NVDA", "NVIDIA Corporation", "Semiconductors", "22", "118.50"),
            holding(core, "MSFT", "Microsoft Corporation", "Cloud & AI", "8", "398.00"),
            holding(core, "JPM", "JPMorgan Chase & Co.", "Financials", "10", "221.00")
        );
        holdingRepo.saveAll(holdings);

        List<StockTransaction> txs = List.of(
            tx(core, "AAPL", "BUY", "15", "208.40", "3126.00"),
            tx(core, "NVDA", "BUY", "22", "118.50", "2607.00"),
            tx(core, "MSFT", "BUY", "8", "398.00", "3184.00"),
            tx(core, "JPM", "BUY", "10", "221.00", "2210.00")
        );
        txRepo.saveAll(txs);
    }

    private static PortfolioHolding holding(
        Portfolio p, String symbol, String name, String sector, String qty, String avgPrice
    ) {
        PortfolioHolding h = new PortfolioHolding();
        h.setPortfolio(p);
        h.setSymbol(symbol);
        h.setCompanyName(name);
        h.setSector(sector);
        h.setQuantity(new BigDecimal(qty));
        h.setAvgBuyPrice(new BigDecimal(avgPrice));
        return h;
    }

    private static StockTransaction tx(
        Portfolio p, String symbol, String type, String qty, String price, String total
    ) {
        StockTransaction t = new StockTransaction();
        t.setPortfolio(p);
        t.setSymbol(symbol);
        t.setTradeType(type);
        t.setQuantity(new BigDecimal(qty));
        t.setPrice(new BigDecimal(price));
        t.setTotalAmount(new BigDecimal(total));
        return t;
    }
}
