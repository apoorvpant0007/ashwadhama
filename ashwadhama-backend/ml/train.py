"""Train a documentation-pattern classifier. Standard library only, Python 3.11+."""
from __future__ import annotations

import json
import random
import statistics
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "src/main/resources/ml"
SEED = 20261227
LABELS = ["MIXED", "BRANCH", "ONSET", "BOTH"]
FEATURES = ["relatives", "largestBranch", "mappedOnLargestBranchPct", "branchGenerations",
            "generations", "knownOnsets", "onsetSpan", "medianPairGap"]
MAX_DEPTH, MIN_LEAF, N_TREES = 6, 32, 35


def features(roster, observed):
    # The label is never an input. Each row is one recurring condition in one family.
    counts = Counter(side for side, gen, age in observed)
    top = max(counts["P"], counts["M"])
    sides = [s for s in ("P", "M") if counts[s] == top and top]
    mapped = max((sum(s == side for s, _ in roster) for side in sides), default=0)
    depth = max((len({g for s, g, _ in observed if s == side}) for side in sides), default=0)
    ages = sorted(age for _, _, age in observed if age is not None)
    gaps = sorted(b-a for i, a in enumerate(ages) for b in ages[i+1:])
    return [len(observed), top, 100*mapped//len(roster), depth, len({g for _, g, _ in observed}),
            len(ages), ages[-1]-ages[0] if gaps else -1, int(statistics.median(gaps)) if gaps else -1]


def generate(rng, stress=False):
    """Generate latent scenarios first, then sample incomplete histories from them.

    Rates and ages are arbitrary simulation knobs, not epidemiological estimates.
    """
    y = rng.randrange(4)
    roster = []
    for s in ("M", "P"):
        roster += [(s, 1)] * rng.randint(1, 2)
        roster += [(s, 2)] * rng.randint(1, 5 if stress else 4)
    roster += [("S", 3)] * rng.randint(0, 3)
    count = rng.choices([2, 3, 4, 5, 6, 7, 8], [35, 24, 18, 10, 7, 4, 2])[0]
    count = min(count, len(roster))
    favored = rng.choice(["M", "P"])
    center = rng.randint(26, 66)
    spread = rng.uniform(2, 8 if stress else 5) if y & 2 else rng.uniform(11, 23)
    missing = rng.uniform(.32, .65) if stress else rng.uniform(.02, .32)
    pool = roster.copy()
    observed = []
    for _ in range(count):
        candidates = [r for r in pool if r[0] == favored]
        if y & 1 and candidates and rng.random() < (.63 if stress else .89):
            choice = rng.choice(candidates)
        else:
            choice = rng.choice(pool)
        pool.remove(choice)
        age = min(95, max(0, round(rng.gauss(center, spread))))
        observed.append((*choice, None if rng.random() < missing else age))
    return features(roster, observed), y


def dataset(size, seed, stress=False):
    rng = random.Random(seed)
    return [generate(rng, stress) for _ in range(size)]


def fit_tree(rows, rng):
    """Bootstrap CART tree with random feature subsets, histogram splits and Gini gain."""
    tree = []

    def grow(samples, depth):
        pos = len(tree)
        n = len(samples)
        cnt = [0]*4
        for _, y in samples:
            cnt[y] += 1
        tree.append([-1, *cnt])
        if depth >= MAX_DEPTH or n < 2*MIN_LEAF or max(cnt) == n:
            return pos
        best = sum(c*c for c in cnt)/n + 1e-9
        split = None
        for f in rng.sample(range(len(FEATURES)), 4):
            hist = {}
            for x, y in samples:
                v = x[f]
                if v not in hist:
                    hist[v] = [0]*4
                hist[v][y] += 1
            left, right = [0]*4, cnt.copy()
            nl = 0
            for v in sorted(hist):
                for j, c in enumerate(hist[v]):
                    left[j] += c
                    right[j] -= c
                    nl += c
                if nl < MIN_LEAF or n-nl < MIN_LEAF:
                    continue
                score = sum(c*c for c in left)/nl + sum(c*c for c in right)/(n-nl)
                if score > best:
                    best, split = score, (f, v)
        if split:
            f, v = split
            lo, hi = [], []
            for sample in samples:
                (lo if sample[0][f] <= v else hi).append(sample)
            tree[pos] = [f, v, grow(lo, depth+1), grow(hi, depth+1)]
        return pos

    grow(rng.choices(rows, k=len(rows)), 0)
    return tree


def predict(trees, x):
    votes = [0.0]*4
    for tree in trees:
        node = tree[0]
        while node[0] >= 0:
            node = tree[node[2] if x[node[0]] <= node[1] else node[3]]
        size = sum(node[1:])
        for j in range(4):
            votes[j] += node[j+1]/size
    winner = max(range(4), key=votes.__getitem__)
    return winner, votes[winner]/len(trees)


def decide(x, pred, threshold):
    # Abstain when a suggested topic cannot be traced to observed records.
    label, score = pred
    if score < threshold or x[0] > 8:
        return None
    if label & 1 and (x[1] < 2 or 2*x[1] <= x[0]):
        return None
    if label & 2 and x[5] < 2:
        return None
    return label


def baseline(x):
    # Fixed before fitting. This is a documentation heuristic, not medical guidance.
    return int(x[1] * 2 > x[0]) + 2*int(x[5] >= 2 and x[6] <= 10)


def metrics(rows, preds):
    matrix = [[0]*4 for _ in range(4)]
    for (_, y), p in zip(rows, preds, strict=True):
        if p is not None:
            matrix[y][p] += 1
    n = sum(map(sum, matrix))
    scores = {}
    for j, label in enumerate(LABELS):
        tp, actual, called = matrix[j][j], sum(matrix[j]), sum(r[j] for r in matrix)
        scores[label] = {"precision":tp/max(1,called), "recall":tp/max(1,actual),
                         "f1":2*tp/max(1,actual+called), "support":actual}
    return {"classified": n, "total":len(rows), "coverage":n/len(rows),
            "accuracy":sum(matrix[j][j] for j in range(4))/n if n else None,
            "macro_f1":statistics.mean(c["f1"] for c in scores.values()) if n else None,
            "by_class": scores if n else None, "confusion_true_by_predicted":matrix}


def permutation_drops(forest, rows, accuracy):
    # Shuffle related measurements together to preserve their internal dependencies.
    rng = random.Random(SEED+5)
    drops = {}
    for name, indices in {"branch": [1,2,3], "ages": [5,6,7], "generations":[4]}.items():
        results = []
        for repeat in range(3):
            shuffled = list(rows)
            rng.shuffle(shuffled)
            hits = 0
            for (x,y), (z,_) in zip(rows, shuffled):
                altered = x.copy()
                for index in indices:
                    altered[index] = z[index]
                hits += predict(forest,altered)[0] == y
            results.append(accuracy - hits/len(rows))
        drops[name] = statistics.mean(results)
    return drops


def evaluate(trees, rows, threshold):
    scores = [predict(trees, x) for x, _ in rows]
    selected = [decide(r[0], p, threshold) for r, p in zip(rows, scores)]
    return {"fixed_rule":metrics(rows,[baseline(x) for x,_ in rows]),
            "forest_all":metrics(rows,[p for p, _ in scores]),
            "guarded":metrics(rows, selected),
            "rule_same_subset":metrics(rows,[baseline(x) if p is not None else None
                                             for (x,_), p in zip(rows,selected)])}


def run():
    train, validation = dataset(18000, SEED), dataset(4000, SEED+1)
    rng = random.Random(SEED+2)
    forest = [fit_tree(train,rng) for _ in range(N_TREES)]
    candidates = [predict(forest,x) for x,_ in validation]
    table = []
    for cut in range(35,86,5):
        estimates = [decide(r[0],p,cut/100) for r,p in zip(validation,candidates)]
        result = metrics(validation, estimates)
        table.append(dict(threshold=cut/100,accuracy=result["accuracy"],coverage=result["coverage"]))
    # Freeze the threshold on validation before generating either evaluation set.
    acceptable = [r for r in table if r["accuracy"] >= .80 and r["coverage"] >= .1]
    threshold = acceptable[0]["threshold"] if acceptable else .60
    model = dict(version="history-patterns-1", labels=LABELS, features=FEATURES,
                 threshold=threshold, trees=forest)
    OUT.mkdir(parents=True,exist_ok=True)
    file = OUT / "history-patterns.json"
    file.write_text(json.dumps(model,separators=(",",":"))+"\n",encoding="utf-8")
    exported = json.loads(file.read_text(encoding="utf-8"))
    test = dataset(6000, SEED+3)
    stress = dataset(3000, SEED+4, stress=True)
    report = dict(version=model["version"], seed=SEED, training_families=len(train),
                  validation_families=len(validation), validation_selection=table,
                  threshold=threshold, classes=LABELS, trees=N_TREES, depth=MAX_DEPTH, min_leaf=MIN_LEAF,
                  test=evaluate(exported["trees"], test, threshold),
                  stress=evaluate(exported["trees"], stress, threshold))
    for key, group in [("two_relatives",lambda x:x[0]==2),
                       ("few_onsets",lambda x:x[5]<2), ("three_or_more",lambda x:x[0]>=3)]:
        report[key] = evaluate(forest,[r for r in test if group(r[0])],threshold)
    report["group_permutation_drop"] = permutation_drops(
        exported["trees"], test, report["test"]["forest_all"]["accuracy"])
    (ROOT/"ml/evaluation.json").write_text(json.dumps(report,indent=2)+"\n",encoding="utf-8")
    for group in ("test","stress","two_relatives","few_onsets","three_or_more"):
        print(group, {k:tuple(round(v[f],4) if v[f] is not None else None
                              for f in ("accuracy","coverage","macro_f1"))
                      for k,v in report[group].items()})
    print("Permutation drops",report["group_permutation_drop"])
    print("threshold",threshold,"artifact",file.name,file.stat().st_size,"bytes")


if __name__ == "__main__":
    run()
