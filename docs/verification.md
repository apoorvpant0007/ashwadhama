# Local verification checklist

[Overview](../README.md) · [API examples](../ashwadhama-backend/README.md) · [Model evaluation](../ashwadhama-backend/ml/MODEL.md)

Use fictional records in a new browser profile and a disposable local database. These are manual checks with expected results.

## Browser

| Action | Expected result |
| --- | --- |
| Open `index.html` and select **Try Demo Account** | Aarav Sharma's dashboard appears with family totals and reminders. |
| Select a relative in **Family Tree** and edit an onset age | The detail view reflects the edit. Reloading keeps the edit when browser storage is available. |
| Open **Patterns** and choose a repeated condition | The review shows the underlying family evidence and a question or a reason for withholding one. |
| Export a pending reminder | A `screenings.ics` file is available for calendar import. |
| Select **Copy Summary** in **Doctor Summary** | A toast confirms copying, or a selectable text field appears if clipboard access is unavailable. |
| Open **Doctor Summary** and choose **Print / Save as PDF** | The browser shows the printable brief. Cancel to avoid creating a file. |

## API

Start the [local services](../README.md#run-the-api). In [Swagger UI](http://localhost:8080/swagger-ui/index.html), follow the registration and authorization steps in the [API examples](../ashwadhama-backend/README.md#first-request-in-swagger).

1. Confirm the health endpoint responds and `GET /api/users/me` returns the newly created fictional account.
2. Create three members using `POST /api/family/members`. Record their returned UUIDs.

| Name | Relation | Generation | Lineage | Living |
| --- | --- | --- | --- | --- |
| Dev | Father | 2 | PATERNAL | true |
| Mira | Aunt | 2 | PATERNAL | true |
| Jay | Grandfather | 1 | PATERNAL | true |

3. Add a `PARENT` link from Jay to Dev and a `SIBLING` link from Dev to Mira. Confirm both appear in `GET /api/family/relationships`.
4. Add the following condition to Dev and Mira under `POST /api/family/members/{memberId}/records`. Use 48 and 34 respectively.

```json
{
  "conditionName": "Type 2 diabetes",
  "category": "METABOLIC",
  "onsetAge": 48,
  "severity": "UNKNOWN",
  "status": "MANAGED",
  "notes": "Fictional example"
}
```

5. Call `GET /api/analysis/patterns`. The expected tier is `MODERATE`. Add the same condition to Jay with onset age 56. The expected tier is now `ELEVATED` because three relatives span two generations.
6. Check `GET /api/analysis/model` separately. Compare the reported evidence with `GET /api/reports/summary`, then open the HTML from `GET /api/reports/summary/print`.
7. With the provider disabled, send `{"consentToAggregateProcessing":false}` to `POST /api/ai/insights`. Expect locally selected topics.

## Rebuild the model

The exported model is already included. To reproduce training with Python 3.11+ and package the Java app with JDK 21 and Maven 3.9+, run the following from the repository root in a clean working copy. This regenerates tracked model files.

```sh
cd ashwadhama-backend
python ml/train.py
python ml/embed.py ../index.html
mvn -B package
```

Review changes to [evaluation.json](../ashwadhama-backend/ml/evaluation.json) alongside the model artifact and the inline copy in the demo. Compare coverage as well as accuracy among labeled cases. Rebuild the Docker image if running through Compose.
