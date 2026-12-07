package com.angelseb.ventasinventarios.common.web;

import com.angelseb.ventasinventarios.common.error.ApiException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Locale;
import java.util.Set;

public record PageResponse<T>(List<T> items, int page, int size, long totalElements) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements());
    }

    public static PageRequest request(int page, int size, String sort, Set<String> allowedFields) {
        if ((long) page * size > Integer.MAX_VALUE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PAGE", "La página solicitada está fuera del rango permitido.");
        }
        String[] options = sort.split(",", -1);
        if (options.length > 2 || !allowedFields.contains(options[0])) {
            throw invalidSort();
        }
        String direction = options.length == 1 ? "asc" : options[1].toLowerCase(Locale.ROOT);
        if (!direction.equals("asc") && !direction.equals("desc")) {
            throw invalidSort();
        }
        var order = Sort.by(Sort.Direction.fromString(direction), options[0]);
        if (!options[0].equals("id")) {
            order = order.and(Sort.by("id"));
        }
        return PageRequest.of(page, size, order);
    }

    private static ApiException invalidSort() {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SORT", "El campo o la dirección de orden no es válido.");
    }
}
