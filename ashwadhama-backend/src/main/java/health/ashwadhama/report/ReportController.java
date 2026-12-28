package health.ashwadhama.report;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import static org.springframework.web.util.HtmlUtils.htmlEscape;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final ReportService reports;
    ReportController(ReportService reports) { this.reports = reports; }

    @GetMapping("/summary")
    public ReportService.Brief summary() { return reports.summary(); }

    @GetMapping(value="/summary/print",produces="text/html;charset=UTF-8")
    public ResponseEntity<String> print() {
        var brief = reports.summary();
        var html = new StringBuilder("""
            <!doctype html><html lang="en"><meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <title>Ashwadhama | Doctor visit brief</title><style>
            body{max-width:48rem;margin:2rem auto;padding:0 1rem;color:#173340;font:15px/1.45 system-ui}
            h1,h2{color:#0f766e;margin-bottom:.3em}h2{font-size:1.1em}p{margin:.4em 0}
            section{border-top:1px solid #aac5bf;margin-top:1em}li{break-inside:avoid}
            @media print{body{font-size:10pt;margin:0;padding:0}h2{break-after:avoid}}
            </style><body><h1>Ashwadhama · Doctor visit brief</h1>
            """);
        html.append(brief.generatedOn()).append(" · ").append(brief.mappedMembers())
            .append(" members · ").append(brief.medicalRecords()).append(" records");
        brief.byLineage().forEach((lineage,conditions) -> {
            html.append("<section><h2>").append(lineage).append("</h2>");
            conditions.forEach((condition,lines) -> {
                html.append("<p><strong>").append(htmlEscape(condition)).append("</strong></p><ul>");
                for (var row: lines) {
                    html.append("<li>").append(htmlEscape(row.name())).append(" · ")
                        .append(htmlEscape(row.relation())).append(row.living()?"":" (deceased)")
                        .append(" · Onset ").append(row.onsetAge()==null?"unknown":row.onsetAge())
                        .append(" · ").append(row.status()).append(" · Severity ").append(row.severity()).append("</li>");
                }
                html.append("</ul>");
            });
            html.append("</section>");
        });
        html.append("<section><h2>Questions for my clinician</h2><ul>");
        brief.questions().forEach(q -> html.append("<li>").append(htmlEscape(q)).append("</li>"));
        html.append("</ul></section><p>").append(htmlEscape(brief.analysis().disclaimer())).append("</p>");
        if (brief.modelReview().reviews().stream().anyMatch(r -> r.suggested())) {
            html.append("<p>Some questions were selected using a model trained on simulated families.</p>");
        }
        html.append("</body></html>");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=ashwadhama-brief.html")
            .contentType(MediaType.parseMediaType("text/html;charset=UTF-8")).body(html.toString());
    }
}
