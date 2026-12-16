package com.innodaredevil.dbbridge.account;

import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/account")
public class AccountController {
    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping
    public AccountDtos.Status status(Principal principal) {
        return accountService.status(principal.getName());
    }

    @PutMapping
    public AccountDtos.Status change(
        Principal principal,
        @RequestBody AccountDtos.ChangeRequest request
    ) {
        return accountService.change(principal.getName(), request);
    }

    @DeleteMapping("/sessions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void endSessions(Principal principal) {
        accountService.endSessions(principal.getName());
    }
}
