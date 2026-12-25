#!/usr/bin/env bash
# rescue 快照：把"只存在于一处、丢了就没了"的内容落成耐久介质。
#
# ## 为什么需要它
#
# 导入过程中有大量内容只存在于「本地工作树的未提交改动」或「某个远端分支」里：
#   - data_collector 的 28 项未提交改动（含内置调度器实现）
#   - contrib 工作区的 aegisreceiver（28 个文件）
#   - flink-cdc 的 87 项已暂存删除（删的正是要废弃的 3 个作业，需要留证）
#   - spancountprocessor（只在 release/v0.145.x 分支，本地工作区没有）
#
# 未提交改动不是耐久介质：`git checkout .`、`git clean -fd`、`git stash`、
# 换机器、IDE 的 revert 都能一次抹掉。这个脚本把它们导出成 tar.gz + 补丁，
# 放在仓库之外的 rescue 目录里。
#
# ## 只读保证
#
# 本脚本只执行 `git status` / `git diff` / `git show` / `git ls-tree` / `tar`。
# 不 commit、不 stash、不 checkout、不切分支、不改索引。
#
# 用法：
#   tools/rescue/rescue.sh                    # 导出到 ../omnitracing-rescue
#   tools/rescue/rescue.sh --out /path        # 指定输出目录
#   tools/rescue/rescue.sh --list             # 只列出将导出什么，不写文件

set -uo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
OUT="$(cd "$ROOT/.." && pwd)/omnitracing-rescue"
STAMP="$(date +%Y%m%d)"
LIST_ONLY=0

while [ $# -gt 0 ]; do
  case "$1" in
    --out)  OUT="$2"; shift 2 ;;
    --list) LIST_ONLY=1; shift ;;
    -h|--help) sed -n '2,28p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'; exit 0 ;;
    *) printf '未知参数：%s\n' "$1" >&2; exit 64 ;;
  esac
done

GRN=$'\033[32m'; YEL=$'\033[33m'; RED=$'\033[31m'; RST=$'\033[0m'
say() { printf '%s\n' "$*"; }

# 需要 rescue 的仓（只留真正有"独一份"内容的）
REPOS=(data_collector flink-cdc opentelemetry-collector-contrib)
# 额外要导出的分支内容（本地工作区没有，只在分支上）
BRANCH_EXTRACTS=(
  "opentelemetry-collector-contrib|release/v0.145.x|processor/spancountprocessor"
)

say "仓库根：$ROOT"
say "输出目录：$OUT"
say ""

# ---- 1. 清单：每个仓有什么
say "── 待 rescue 内容清单 ──"
total=0
for r in "${REPOS[@]}"; do
  [ -d "$ROOT/$r/.git" ] || { say "${YEL}! $r 不是 git 仓，跳过${RST}"; continue; }
  n=$(git -C "$ROOT/$r" status --porcelain 2>/dev/null | wc -l | tr -d ' ')
  total=$((total + n))
  state=$([ "$n" -eq 0 ] && echo "干净" || echo "有改动")
  printf '  %-40s %3s 项（%s）\n' "$r" "$n" "$state"
  [ "$LIST_ONLY" -eq 0 ] && git -C "$ROOT/$r" status --porcelain 2>/dev/null | sed 's/^/      /' | head -40
  [ "$n" -gt 40 ] && say "      ...（其余省略，完整清单见导出包内的 status.txt）"
done

for e in "${BRANCH_EXTRACTS[@]}"; do
  IFS='|' read -r repo branch path <<<"$e"
  if git -C "$ROOT/$repo" rev-parse --verify "origin/$branch" >/dev/null 2>&1; then
    c=$(git -C "$ROOT/$repo" ls-tree -r --name-only "origin/$branch" -- "$path" 2>/dev/null | wc -l | tr -d ' ')
    printf '  %-40s %3s 文件（origin/%s:%s）\n' "$repo@$branch" "$c" "$branch" "$path"
  else
    printf '  %-40s %s\n' "$repo@$branch" "${YEL}分支不存在（跳过）${RST}"
  fi
done

say ""
say "合计未提交项：$total"

if [ "$LIST_ONLY" -eq 1 ]; then
  say ""
  say "（--list 模式，未写任何文件）"
  exit 0
fi

# ---- 2. 导出
mkdir -p "$OUT" || { say "${RED}无法创建 $OUT${RST}"; exit 1; }

say ""
say "── 导出 ──"
for r in "${REPOS[@]}"; do
  [ -d "$ROOT/$r/.git" ] || continue
  n=$(git -C "$ROOT/$r" status --porcelain 2>/dev/null | wc -l | tr -d ' ')
  [ "$n" -eq 0 ] && { say "  ${GRN}✓${RST} $r 干净，无需 rescue"; continue; }

  dest="$OUT/rescue-$r-$STAMP"
  mkdir -p "$dest"

  # a. 完整状态清单（含已暂存/未暂存/未跟踪）
  git -C "$ROOT/$r" status --porcelain=v1 >"$dest/status.txt" 2>&1

  # b. 相对 HEAD 的完整补丁（含已暂存的删除，所以用 HEAD 而不是 --cached）
  git -C "$ROOT/$r" diff HEAD >"$dest/changes.patch" 2>&1

  # c. 未跟踪文件单独打包（patch 里没有它们）
  git -C "$ROOT/$r" ls-files --others --exclude-standard -z 2>/dev/null \
    | tar -czf "$dest/untracked.tar.gz" --null -T - -C "$ROOT/$r" 2>/dev/null \
    || true

  # d. HEAD 快照（补丁无法应用的兜底）
  ( cd "$ROOT/$r" && git archive --format=tar.gz -o "$dest/head-snapshot.tar.gz" HEAD 2>/dev/null ) || true

  say "  ${GRN}✓${RST} $r → $(basename "$dest")"
  say "      status $(wc -l <"$dest/status.txt" | tr -d ' ') 行 / patch $(wc -l <"$dest/changes.patch" | tr -d ' ') 行"
done

# 分支内容导出
for e in "${BRANCH_EXTRACTS[@]}"; do
  IFS='|' read -r repo branch path <<<"$e"
  git -C "$ROOT/$repo" rev-parse --verify "origin/$branch" >/dev/null 2>&1 || continue
  name="$(basename "$path")"
  f="$OUT/rescue-${repo}-${name}-${branch//\//_}-$STAMP.tar.gz"
  ( cd "$ROOT/$repo" && git archive --format=tar.gz -o "$f" "origin/$branch" -- "$path" 2>/dev/null ) \
    && say "  ${GRN}✓${RST} ${repo}@${branch}:${path} → $(basename "$f")"
done

# ---- 3. 校验：导出物可解包且非空
say ""
say "── 校验 ──"
bad=0
for f in "$OUT"/*"$STAMP"*.tar.gz; do
  [ -f "$f" ] || continue
  if tar -tzf "$f" >/dev/null 2>&1; then
    n=$(tar -tzf "$f" 2>/dev/null | wc -l | tr -d ' ')
    if [ "$n" -gt 0 ]; then
      say "  ${GRN}✓${RST} $(basename "$f")（${n} 项）"
    else
      say "  ${YEL}!${RST} $(basename "$f") 为空包"; bad=1
    fi
  else
    say "  ${RED}✗${RST} $(basename "$f") 无法解包"; bad=1
  fi
done

# 目录形态的导出（每个仓一个目录）：逐个检查包内产物
for d in "$OUT"/rescue-*-"$STAMP"; do
  [ -d "$d" ] || continue
  bn=$(basename "$d")
  # status.txt 必须非空（证明确实有改动被记录）
  if [ -s "$d/status.txt" ]; then
    say "  ${GRN}✓${RST} $bn/status.txt（$(wc -l <"$d/status.txt" | tr -d ' ') 行）"
  else
    say "  ${RED}✗${RST} $bn/status.txt 缺失或为空"; bad=1
  fi
  # changes.patch 必须可被 git apply --check 接受——这是它能被恢复的前提。
  # 关键：不能在原仓里检查。原仓工作区已经是"patch 之后"的状态，把 patch 再
  # 应用一次必然失败，那会把"可恢复"误判成"不可恢复"（假阴性）。
  # 做法：从原仓 clone 出 HEAD 的干净副本，在副本里 apply --check。
  if [ -s "$d/changes.patch" ]; then
    repo="${bn#rescue-}"; repo="${repo%-$STAMP}"
    verify="$OUT/.verify-$repo"
    rm -rf "$verify"
    if git clone -q --no-hardlinks --no-checkout "$ROOT/$repo" "$verify" >/dev/null 2>&1 \
       && git -C "$verify" checkout -q HEAD >/dev/null 2>&1; then
      if git -C "$verify" apply --check --3way "$d/changes.patch" >/dev/null 2>&1; then
        say "  ${GRN}✓${RST} $bn/changes.patch 在干净 HEAD 上可应用（$(wc -l <"$d/changes.patch" | tr -d ' ') 行）"
      else
        say "  ${RED}✗${RST} $bn/changes.patch 在干净 HEAD 上无法应用——rescue 不可恢复"; bad=1
      fi
      rm -rf "$verify"
    else
      say "  ${YEL}!${RST} $bn/changes.patch 无法验证（clone 失败），请人工确认"
    fi
  else
    say "  ${RED}✗${RST} $bn/changes.patch 缺失或为空"; bad=1
  fi
  [ -s "$d/head-snapshot.tar.gz" ] \
    && say "  ${GRN}✓${RST} $bn/head-snapshot.tar.gz 存在" \
    || say "  ${YEL}!${RST} $bn/head-snapshot.tar.gz 缺失"
done

say ""
if [ "$bad" -eq 0 ]; then
  say "${GRN}rescue 完成${RST}：$OUT"
  say "提示：这个目录必须放在仓库之外，且不纳入 .gitignore 的管辖范围。"
else
  say "${RED}rescue 有失败项${RST}，见上。"
  exit 1
fi
