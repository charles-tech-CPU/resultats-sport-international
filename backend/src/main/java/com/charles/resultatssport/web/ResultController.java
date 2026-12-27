package com.charles.resultatssport.web;

import com.charles.resultatssport.domain.Sport;
import com.charles.resultatssport.service.ResultService;
import com.charles.resultatssport.service.ResultService.BatchReport;
import com.charles.resultatssport.service.ResultService.Page;
import com.charles.resultatssport.service.ResultService.Query;
import com.charles.resultatssport.service.ResultService.Result;
import com.charles.resultatssport.service.ResultService.ResultIn;
import com.charles.resultatssport.service.ResultService.SportCount;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ResultController {

    private final ResultService results;

    public ResultController(ResultService results) {
        this.results = results;
    }

    /** Recherche : ?sport=RUGBY&sport=MMA&from=2026-12-01&to=2026-12-31&q=france&competition=...&page=0&size=50 */
    @GetMapping("/results")
    public Page search(
            @RequestParam(required = false) List<Sport> sport,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String competition,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        if (page < 0 || size < 1 || size > 200) {
            throw new IllegalArgumentException("page >= 0 et size entre 1 et 200");
        }
        return results.search(new Query(sport, from, to, q, competition), page, size);
    }

    @GetMapping("/results/{id}")
    public Result get(@PathVariable long id) {
        return results.get(id);
    }

    /** Ajoute un resultat (201), ou met a jour celui de meme externalRef (200). */
    @PostMapping("/results")
    public ResponseEntity<Result> create(@Valid @RequestBody ResultIn body) {
        Map.Entry<Result, Boolean> saved = results.save(body);
        return ResponseEntity.status(saved.getValue() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(saved.getKey());
    }

    /** Toute la veille d'un coup (500 resultats au plus) : tout ou rien. */
    @PostMapping("/results/batch")
    public BatchReport batch(@RequestBody @NotEmpty @Size(max = 500) List<@Valid ResultIn> body) {
        return results.saveAll(body);
    }

    @PutMapping("/results/{id}")
    public Result update(@PathVariable long id, @Valid @RequestBody ResultIn body) {
        return results.update(id, body);
    }

    @DeleteMapping("/results/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        results.delete(id);
    }

    @GetMapping("/sports")
    public List<SportCount> sports(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return results.sports(from, to);
    }

    @GetMapping("/competitions")
    public List<String> competitions(@RequestParam(required = false) Sport sport) {
        return results.competitions(sport);
    }
}
