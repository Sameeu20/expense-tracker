package com.expensetracker.core.imports;

import com.expensetracker.core.imports.ImportDtos.ConfirmRequest;
import com.expensetracker.core.imports.ImportDtos.ConfirmResponse;
import com.expensetracker.core.imports.ImportDtos.ImportResponse;
import com.expensetracker.core.shared.ApiException;
import com.expensetracker.core.shared.CurrentUser;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/imports")
class ImportController {

    static final long MAX_BYTES = 15L * 1024 * 1024;

    private final ImportService imports;

    ImportController(ImportService imports) {
        this.imports = imports;
    }

    /** Upload a PDF bank statement. The rows come back for review; confirm them to add transactions. */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<ImportResponse> upload(@AuthenticationPrincipal Jwt jwt, @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) String password) throws IOException {
        if (file.getSize() > MAX_BYTES) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "FILE_TOO_LARGE", "Statements up to 15 MB are supported.");
        }
        ImportResponse created = imports.upload(CurrentUser.id(jwt), file.getBytes(), file.getOriginalFilename(),
                password);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /** Recent imports, newest first, without their rows. */
    @GetMapping
    List<ImportResponse> recent(@AuthenticationPrincipal Jwt jwt) {
        return imports.recent(CurrentUser.id(jwt));
    }

    @GetMapping("/{id}")
    ImportResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return imports.get(CurrentUser.id(jwt), id);
    }

    /** Adds the ticked rows as transactions. Likely duplicates start unticked. */
    @PostMapping("/{id}/confirm")
    ConfirmResponse confirm(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody(required = false) ConfirmRequest request) {
        return imports.confirm(CurrentUser.id(jwt), id, request);
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> discard(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        imports.discard(CurrentUser.id(jwt), id);
        return ResponseEntity.noContent().build();
    }
}
