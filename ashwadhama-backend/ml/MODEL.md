# Ashwadhama · Family history model

**Version** history-patterns-1 · **Intended use** Education and prototyping with synthetic data.

This model chooses a discussion prompt about an existing pattern in family records. It has no training data about patient outcomes. It cannot estimate a person's chance of illness, establish inheritance, diagnose a condition, or recommend when to screen.

## Try it

Open the companion index.html and choose **Try Demo Account → Health Insights → Model review**. Select a condition to see the relatives, reported ages at onset and a question for your visit. The example below uses the fresh sample dataset. Older saved demo profiles keep their own records.

| Sample condition | Reported evidence | Result |
|---|---|---|
| Type 2 diabetes | Three paternal relatives, two generations, ages 34, 48 and 56 | BRANCH — a question about details to confirm on the paternal side |
| Heart disease | Two paternal relatives, two generations, ages 52 and 62 | UNCERTAIN — no model question |

These were evaluated with the exported forest in both the standalone app's JavaScript and the authenticated Spring Boot endpoint. The API example used nine simulated relatives, four on each branch and one sibling. The app runs its own copy locally. The API uses its own authenticated PostgreSQL data. The two stores are independent.

## What was learned

A random forest of 35 classification trees was fit to 18,000 independently generated family histories. Each simulated family has one recurring condition, with a hidden scenario sampled **before** generating its observations. The four equally likely generator modes favor one branch (BRANCH), concentrate onset ages around a common value (ONSET), do both (BOTH), or do neither (MIXED). Chance and missing ages can make different modes look identical.

The target is the simulated scenario. These categories were invented to organize questions, without empirical prevalence or medical interpretation. They are not known clinical labels. The model never sees a real patient's history during training. The generator does not enforce a full pedigree, chronological plausibility for every family, or correlations between different conditions.

The app groups each recorded condition by name, ignores case and counts each relative once. The profile owner is excluded. The model input contains eight integers, in order:

1. Number of relatives reporting this condition.
2. Larger of the maternal and paternal counts.
3. Percentage of **all mapped relatives** on that branch, rounded down. On a tie use the larger mapped count.
4. Number of distinct generations on that branch. On a tie use the larger generation count.
5. Number of generations represented overall.
6. Number of known onset ages.
7. Maximum minus minimum reported onset age.
8. Median of all pairwise absolute onset-age gaps, rounded down.

Both gap features use -1 for fewer than two known ages. Siblings count in totals, outside the two branches. Zero is a valid age. Names, raw condition text, dates of birth, notes, usernames and identifiers do not enter the forest. The interface shows observed counts and ages so a user can check the basis of a prompt.

## Evaluation

| Evaluation population | Families | Coverage | Accuracy on covered cases | Macro F1 |
|---|---:|---:|---:|---:|
| Fixed rule, all held-out | 6,000 | 100% | 55.7% | 0.549 |
| Forest before abstention, all held-out | 6,000 | 100% | 63.4% | 0.633 |
| Forest with deployed cutoff | 6,000 | 27.9% | 82.9% | 0.811 |
| Fixed rule on those same 1,676 cases | 6,000 | 27.9% | 75.3% | 0.738 |
| Harder simulation, all cases | 3,000 | 100% | 42.0% | 0.418 |
| Harder simulation with deployed cutoff | 3,000 | 13.8% | 63.6% | 0.571 |

Coverage is the fraction that received a label. The model abstained on 4,324 of 6,000 held-out histories. Of the other 1,676 it matched the generated scenario in 1,389. The fixed rule uses a strict majority on one branch and an onset span of at most ten years. These are synthetic benchmark rules only. A harder simulation widened the age clusters, weakened the branch preference, increased missing ages and changed the roster size distribution. Its guarded subset had **415** classified families.

The minimum support threshold was chosen on 4,000 separate validation families. The first cutoff in 0.35–0.85 (step 0.05) reaching 80% accuracy with at least 10% coverage was 0.65. A tree votes with its leaf class proportions. The threshold applies to the highest average vote, which is **not** a probability of disease. A branch suggestion also needs a strict majority of at least two relatives. Age-based suggestions require two known onset ages. There were no classified cases in the held-out subgroup with fewer than two known ages. A withheld question does not imply a low risk.

The model skips conditions recorded in fewer than two relatives. Above eight relatives with the same condition or with any reported onset age above 95, the app returns OUT_OF_SCOPE. Those inputs were outside the training ranges. Unusually small or unbalanced pedigrees may also behave differently. Across held-out families with exactly two recorded relatives the unfiltered forest was only 0.9 percentage points ahead of the fixed rule.

### Which features mattered?

Shuffling related features between held-out families reduced unfiltered accuracy by 26.3 percentage points for ages, 21.4 points for branch features, and 3.4 points for total generations, averaged over three permutations per group. These are dataset-level sensitivity measurements. Shuffling can produce unrealistic combinations. The drops are not additive and do not establish causation.

## Reproduce

From the ashwadhama-backend directory, use Python 3.11+ with its standard library. The recorded run used Python 3.15, seed 20261227. There is no training-time network call.

```sh
python ml/train.py
python ml/embed.py ../index.html
mvn -B package
```

The second command is only needed for the standalone page. Point it to your copy of index.html if stored elsewhere. Rebuild the JAR or Docker image after retraining. The Python code implements bootstrap sampling, random subsets of four features per split, Gini impurity reduction, maximum depth 6, and a minimum leaf size of 32. Training uses one family per row with disjoint random streams for training, validation, evaluation and stress evaluation. No separate Python service or model provider credentials are needed at runtime.

- [train.py](train.py) generates observations, fits the forest, selects the cutoff, exports and evaluates.
- [evaluation.json](evaluation.json) contains metrics, confusion matrices, coverage, subset results and permutation analysis.
- [history-patterns.json](../src/main/resources/ml/history-patterns.json) contains the inference artifact. Each tree starts at index zero. A split is [feature index, inclusive threshold, left index, right index]. A leaf is [-1, MIXED count, BRANCH count, ONSET count, BOTH count].
- GET /api/analysis/model returns the reviews for the signed-in owner. GET /api/reports/summary includes the same review and up to two model questions. The optional external LLM and the existing recurrence tiers are separate.

This is an engineering prototype. Clinical use would require an appropriate real-world target, consented representative data, external evaluation across independent families, performance review by subgroup and clinician oversight.
