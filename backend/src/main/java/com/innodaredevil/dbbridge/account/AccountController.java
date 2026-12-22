package com.innodaredevil.dbbridge.account;

import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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

    @GetMapping("/users")
    public List<AccountDtos.AccountSummary> listUsers() {
        return accountService.listAccounts();
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountDtos.AccountSummary createUser(
        Principal principal,
        @RequestBody AccountDtos.CreateRequest request
    ) {
        return accountService.create(principal.getName(), request);
    }

    @DeleteMapping("/users/{username}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteUser(Principal principal, @PathVariable String username) {
        accountService.delete(principal.getName(), username);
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
