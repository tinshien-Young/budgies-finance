package com.budgies.finance.transaction.controller;

import com.budgies.finance.auth.service.SessionAuthentication;
import com.budgies.finance.transaction.dto.CreateTransactionRequest;
import com.budgies.finance.transaction.dto.ImportTransactionsResponse;
import com.budgies.finance.transaction.dto.TransactionOptionsResponse;
import com.budgies.finance.transaction.dto.TransactionResponse;
import com.budgies.finance.transaction.dto.UpdateTransactionRequest;
import com.budgies.finance.transaction.service.TransactionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService transactionService;
    private final SessionAuthentication sessionAuthentication;

    public TransactionController(
            TransactionService transactionService,
            SessionAuthentication sessionAuthentication
    ) {
        this.transactionService = transactionService;
        this.sessionAuthentication = sessionAuthentication;
    }

    @GetMapping
    public List<TransactionResponse> list(HttpServletRequest request) {
        return transactionService.list(currentUserId(request));
    }

    @GetMapping("/{transactionId}")
    public TransactionResponse get(
            @PathVariable UUID transactionId,
            HttpServletRequest request
    ) {
        return transactionService.get(currentUserId(request), transactionId);
    }

    @GetMapping("/options")
    public TransactionOptionsResponse options(HttpServletRequest request) {
        return transactionService.options(currentUserId(request));
    }

    @PostMapping
    public ResponseEntity<TransactionResponse> create(
            @Valid @RequestBody CreateTransactionRequest body,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(201).body(transactionService.createManual(currentUserId(request), body));
    }

    @PatchMapping("/{transactionId}")
    public TransactionResponse update(
            @PathVariable UUID transactionId,
            @Valid @RequestBody UpdateTransactionRequest body,
            HttpServletRequest request
    ) {
        return transactionService.update(currentUserId(request), transactionId, body);
    }

    @DeleteMapping("/{transactionId}")
    public ResponseEntity<Void> delete(
            @PathVariable UUID transactionId,
            HttpServletRequest request
    ) {
        transactionService.delete(currentUserId(request), transactionId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportTransactionsResponse> importCsv(
            @RequestPart("file") MultipartFile file,
            @RequestParam(defaultValue = "CSV Import") String accountName,
            @RequestParam(defaultValue = "AUD") String currency,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(201)
                .body(transactionService.importCsv(currentUserId(request), file, accountName, currency));
    }

    @GetMapping(value = "/export", produces = "text/csv")
    public ResponseEntity<byte[]> export(HttpServletRequest request) {
        byte[] csv = transactionService.exportCsv(currentUserId(request));
        String filename = "transactions-" + LocalDate.now() + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(csv);
    }

    private UUID currentUserId(HttpServletRequest request) {
        return sessionAuthentication.requireUserId(request);
    }
}
