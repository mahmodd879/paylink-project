package com.paylink.paylink.biller.catalog;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

import com.paylink.paylink.audit.AuditService;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class BillerCatalogServiceTest {
    @Test
    void rejectsMissingBillerCode() {
        BillerCatalogService service = newService();

        assertThrows(
                IllegalArgumentException.class,
                () -> service.createBiller(
                        new CreateBillerCommand(
                                "",
                                "ElectroCo",
                                "REST_JSON",
                                List.of()
                        ),
                        "test-admin"
                )
        );
    }

    @Test
    void rejectsMissingBillerName() {
        BillerCatalogService service = newService();

        assertThrows(
                IllegalArgumentException.class,
                () -> service.createBiller(
                        new CreateBillerCommand(
                                "ELECTRO",
                                "",
                                "REST_JSON",
                                List.of(new CreateBillerCommand.ServiceCommand(
                                        "ELECTRICITY",
                                        "Electricity",
                                        new BillerAmountRange(
                                                new BigDecimal("10.00"),
                                                new BigDecimal("500.00")
                                        ),
                                        List.of()
                                ))
                        ),
                        "test-admin"
                )
        );
    }

    @Test
    void rejectsBillerWithoutAnyServices() {
        BillerCatalogService service = newService();

        assertThrows(
                IllegalArgumentException.class,
                () -> service.createBiller(
                        new CreateBillerCommand(
                                "ELECTRO",
                                "ElectroCo",
                                "REST_JSON",
                                List.of()
                        ),
                        "test-admin"
                )
        );
    }

    @Test
    void rejectsUnsupportedProtocol() {
        BillerCatalogService service = newService();

        assertThrows(
                IllegalArgumentException.class,
                () -> service.createBiller(
                        new CreateBillerCommand(
                                "ELECTRO",
                                "ElectroCo",
                                "FTP",
                                List.of(new CreateBillerCommand.ServiceCommand(
                                        "ELECTRICITY",
                                        "Electricity",
                                        new BillerAmountRange(
                                                new BigDecimal("1.00"),
                                                new BigDecimal("1000.00")
                                        ),
                                        List.of()
                                ))
                        ),
                        "test-admin"
                )
        );
    }

    @Test
    void rejectsMissingServiceCode() {
        BillerCatalogService service = newService();

        assertThrows(
                IllegalArgumentException.class,
                () -> service.createBiller(
                        new CreateBillerCommand(
                                "ELECTRO",
                                "ElectroCo",
                                "REST_JSON",
                                List.of(new CreateBillerCommand.ServiceCommand(
                                        "",
                                        "Electricity",
                                        new BillerAmountRange(
                                                new BigDecimal("10.00"),
                                                new BigDecimal("500.00")
                                        ),
                                        List.of()
                                ))
                        ),
                        "test-admin"
                )
        );
    }

    @Test
    void rejectsMissingServiceName() {
        BillerCatalogService service = newService();

        assertThrows(
                IllegalArgumentException.class,
                () -> service.createBiller(
                        new CreateBillerCommand(
                                "ELECTRO",
                                "ElectroCo",
                                "REST_JSON",
                                List.of(new CreateBillerCommand.ServiceCommand(
                                        "ELECTRICITY",
                                        "",
                                        new BillerAmountRange(
                                                new BigDecimal("10.00"),
                                                new BigDecimal("500.00")
                                        ),
                                        List.of()
                                ))
                        ),
                        "test-admin"
                )
        );
    }

    private BillerCatalogService newService() {
        return new BillerCatalogService(
                mock(BillerRepository.class),
                mock(BillerServiceRepository.class),
                mock(BillerInputFieldRepository.class),
                mock(AuditService.class)
        );
    }
}