package pl.cinerent.common.web;

import java.util.Map;

/**
 * Error body. "code" is translated by the frontend into a Polish message;
 * "detail" is the technical (English) description, e.g. from RAISE_APPLICATION_ERROR.
 */
public record ApiError(String code, String detail, Map<String, Object> data) {
}
