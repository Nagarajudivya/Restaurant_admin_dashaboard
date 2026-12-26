package com.restaurantqr.qr.controller;

import com.restaurantqr.qr.dto.GenerateQrRequest;
import com.restaurantqr.qr.dto.QrCodeResponse;
import com.restaurantqr.qr.dto.QrStatusRequest;
import com.restaurantqr.qr.service.QrCodeService;
import com.restaurantqr.qr.service.QrImageGenerator;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.nio.charset.StandardCharsets;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Owners only: the class-level rule covers every method. */
@RestController
@RequestMapping("/api/v1/restaurants/{restaurantId}/qr-codes")
@PreAuthorize("@restaurantAccess.isOwner(#restaurantId)")
@RequiredArgsConstructor
public class QrCodeController {

    private final QrCodeService qrCodeService;
    private final QrImageGenerator images;

    @GetMapping
    public List<QrCodeResponse> list(@PathVariable Long restaurantId) {
        return qrCodeService.list(restaurantId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public List<QrCodeResponse> generate(@PathVariable Long restaurantId,
                                         @Valid @RequestBody GenerateQrRequest request) {
        return qrCodeService.generate(restaurantId, request);
    }

    @PostMapping("/{id}/regenerate")
    @ResponseStatus(HttpStatus.CREATED)
    public QrCodeResponse regenerate(@PathVariable Long restaurantId, @PathVariable Long id) {
        return qrCodeService.regenerate(restaurantId, id);
    }

    @PatchMapping("/{id}")
    public QrCodeResponse setStatus(@PathVariable Long restaurantId, @PathVariable Long id,
                                    @Valid @RequestBody QrStatusRequest request) {
        return qrCodeService.setStatus(restaurantId, id, request.status());
    }

    /** Images are drawn on request and not stored, so there are no files to keep in step. */
    @GetMapping("/{id}/image")
    public ResponseEntity<byte[]> image(@PathVariable Long restaurantId, @PathVariable Long id,
                                        @RequestParam(defaultValue = "png") @Pattern(regexp = "png|svg") String format,
                                        @RequestParam(defaultValue = "512") @Min(128) @Max(2048) int size) {
        QrCodeResponse code = qrCodeService.getCurrent(restaurantId, id);
        boolean svg = format.equals("svg");
        byte[] content = svg
                ? images.svg(code.url(), size).getBytes(StandardCharsets.UTF_8)
                : images.png(code.url(), size);
        String fileName = "table-" + code.tableNumber().replaceAll("[^\\p{L}\\p{N}]+", "-") + "." + format;
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, svg ? "image/svg+xml" : "image/png")
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(fileName, StandardCharsets.UTF_8).build().toString())
                .body(content);
    }
}
