package com.muster.mieterstrom.web;

import com.muster.mieterstrom.account.api.AccountService;
import com.muster.mieterstrom.account.api.PaymentDetailsCommand;
import com.muster.mieterstrom.catchup.CatchUpCoordinator;
import com.muster.mieterstrom.web.api.AccountApi;
import com.muster.mieterstrom.web.dto.AccountResponse;
import com.muster.mieterstrom.web.dto.PaymentDetailsRequest;
import java.time.Clock;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AccountController implements AccountApi {

    private final CatchUpCoordinator catchUpCoordinator;
    private final AccountService accountService;
    private final Clock clock;

    public AccountController(CatchUpCoordinator catchUpCoordinator, AccountService accountService, Clock clock) {
        this.catchUpCoordinator = catchUpCoordinator;
        this.accountService = accountService;
        this.clock = clock;
    }

    @Override
    public ResponseEntity<AccountResponse> getAccount() {
        catchUpCoordinator.ensureUpToDate();
        return ResponseEntity.ok(ApiDtoMapper.toAccountResponse(accountService.getAccount(clock)));
    }

    @Override
    public ResponseEntity<Void> updatePaymentDetails(PaymentDetailsRequest request) {
        accountService.validatePaymentDetailsAndRejectDemoWrite(new PaymentDetailsCommand(
                request.getPaymentMethod(),
                request.getAccountHolder(),
                request.getIban(),
                request.getInvoiceDelivery()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> requestTermination() {
        accountService.rejectDemoTermination();
        return ResponseEntity.noContent().build();
    }
}
