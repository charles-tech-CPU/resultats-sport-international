package com.charles.resultatssport.web;

import com.charles.resultatssport.service.ConflictException;
import jakarta.persistence.EntityNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;

/**
 * Traduit les erreurs en reponses JSON {"error": "..."} avec un code HTTP adapte, et les
 * journalise avec la requete en cause (methode, chemin, parametres).
 *
 * Erreurs attendues (4xx, base indisponible) : un message clair pour le client, journalise
 * en WARN sans pile. Erreur imprevue : 500 avec un message generique (jamais la trace ni le
 * message interne), journalisee en ERROR avec la pile complete.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    static final String INTERNAL_ERROR =
            "Erreur interne du serveur. Reessaie, et si le probleme persiste, consulte les logs du backend.";
    static final String DATABASE_UNAVAILABLE = "Base de donnees indisponible ou trop lente. Reessaie dans un instant.";
    static final String SOURCE_UNAVAILABLE =
            "Une source externe ne repond pas pour l'instant. Reessaie dans un instant.";
    static final String ALREADY_DONE = "Action deja prise en compte. Recharge la page.";

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(EntityNotFoundException ex, HttpServletRequest request) {
        return expected(HttpStatus.NOT_FOUND, ex.getMessage(), request);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(
            IllegalArgumentException ex, HttpServletRequest request) {
        return expected(HttpStatus.BAD_REQUEST, ex.getMessage(), request);
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<Map<String, String>> handleConflict(ConflictException ex, HttpServletRequest request) {
        return expected(HttpStatus.CONFLICT, ex.getMessage(), request);
    }

    /** Double clic ou deux onglets : la seconde requete arrive sur un etat deja modifie. */
    @ExceptionHandler({OptimisticLockingFailureException.class, DataIntegrityViolationException.class})
    public ResponseEntity<Map<String, String>> handleConcurrent(Exception ex, HttpServletRequest request) {
        return expected(HttpStatus.CONFLICT, ALREADY_DONE, request);
    }

    /** Source externe injoignable ou en erreur. */
    @ExceptionHandler(RestClientException.class)
    public ResponseEntity<Map<String, String>> handleSource(RestClientException ex, HttpServletRequest request) {
        log.error("{} {} : source externe indisponible", request.getMethod(), describe(request), ex);
        return body(HttpStatus.BAD_GATEWAY, SOURCE_UNAVAILABLE);
    }

    /** Corps de requete refuse par @Valid : liste des champs en cause. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleInvalidBody(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        String fields = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + " (" + e.getDefaultMessage() + ")")
                .collect(Collectors.joining(", "));
        return expected(
                HttpStatus.BAD_REQUEST,
                fields.isEmpty() ? "Requete invalide" : "Champs invalides : " + fields,
                request);
    }

    /** Parametre d'URL du mauvais type (ex. /players/abc). */
    @ExceptionHandler(TypeMismatchException.class)
    public ResponseEntity<Map<String, String>> handleTypeMismatch(
            TypeMismatchException ex, HttpServletRequest request) {
        String name = ex.getPropertyName() != null ? ex.getPropertyName() : "?";
        return expected(HttpStatus.BAD_REQUEST, "Parametre invalide : " + name + " = '" + ex.getValue() + "'", request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> handleUnreadable(
            HttpMessageNotReadableException ex, HttpServletRequest request) {
        return expected(HttpStatus.BAD_REQUEST, "Corps de requete illisible ou mal forme (JSON attendu)", request);
    }

    /**
     * Base injoignable, connexion refusee ou requete trop longue : 503, sans le detail
     * technique (hote, port, utilisateur) qui reste dans les logs.
     */
    @ExceptionHandler({
        DataAccessResourceFailureException.class,
        TransientDataAccessResourceException.class,
        QueryTimeoutException.class,
        CannotCreateTransactionException.class
    })
    public ResponseEntity<Map<String, String>> handleDatabaseUnavailable(Exception ex, HttpServletRequest request) {
        log.error("{} {} : base indisponible ({})", request.getMethod(), describe(request), rootMessage(ex), ex);
        return body(HttpStatus.SERVICE_UNAVAILABLE, DATABASE_UNAVAILABLE);
    }

    /**
     * Client parti avant la fin de la reponse (onglet ferme, delai depasse cote navigateur) :
     * rien a lui renvoyer, et pas une erreur du serveur.
     */
    @ExceptionHandler(AsyncRequestNotUsableException.class)
    public void handleClientGone(AsyncRequestNotUsableException ex, HttpServletRequest request) {
        log.debug("{} {} : client deconnecte avant la fin de la reponse", request.getMethod(), describe(request));
    }

    /**
     * Le reste : erreurs du framework deja qualifiees (404 de route, 405, 415, parametre
     * manquant...) avec leur code, et erreurs imprevues en 500 generique.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleUnexpected(Exception ex, HttpServletRequest request) {
        if (ex instanceof ErrorResponse framework) {
            HttpStatusCode status = framework.getStatusCode();
            String detail = framework.getBody().getDetail();
            if (status.is4xxClientError()) {
                return expected(status, detail != null ? detail : "Requete invalide", request);
            }
        }
        log.error("{} {} : erreur imprevue", request.getMethod(), describe(request), ex);
        return body(HttpStatus.INTERNAL_SERVER_ERROR, INTERNAL_ERROR);
    }

    private static ResponseEntity<Map<String, String>> expected(
            HttpStatusCode status, String message, HttpServletRequest request) {
        String text = message == null || message.isBlank() ? "Requete refusee" : message;
        log.warn("{} {} -> {} : {}", request.getMethod(), describe(request), status.value(), text);
        return body(status, text);
    }

    private static ResponseEntity<Map<String, String>> body(HttpStatusCode status, String message) {
        return ResponseEntity.status(status).body(Map.of("error", message));
    }

    /** Chemin et parametres de la requete, pour les logs. */
    static String describe(HttpServletRequest request) {
        String query = request.getQueryString();
        return query == null ? request.getRequestURI() : request.getRequestURI() + "?" + query;
    }

    private static String rootMessage(Throwable ex) {
        Throwable root = ex;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root.getClass().getSimpleName() + ": " + root.getMessage();
    }
}
