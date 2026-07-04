# ToolsArmorRepairOverhaul

A Paper plugin (1.21.11, Java 21) that rebalances gear repair and vanilla tools.
Every value is configurable — see [`config.yml`](src/main/resources/config.yml).
Implementation details live in [CONCEPT.md](CONCEPT.md).

---

## English

**What it does**

1. **Cheap sustainable anvil repair & renaming.** Repairing an item with its
   material costs a small, flat amount of XP (it does not scale with prior work),
   and renaming is always cheap — all **without** changing enchantment costs. How
   much durability each material unit restores is configurable per item and per
   material.

2. **Tool overhaul.** Overrides vanilla tool **durability**, **mining speed**, and
   **mining rules** (e.g. making a block slow to mine and drop nothing for
   under-tier tools). All of these are configurable; nothing is hard-coded. Values
   are applied to items through their components — event-driven and idempotent, so
   there is no per-tick work and no datapack is required.

**Defaults out of the box** (all tunable, this is just the shipped balance):

- **More generous repair** — one material unit restores much more than vanilla's
  25%: 50–75% for tools, 40–60% for armor, and renaming costs a flat **1 level**.
- **Wooden & stone tools are more fragile** — durability lowered to 24 and 64
  (from 59 / 131).
- **Stone mines slower, gold mines much faster** — stone tool speed 4.0 → 3.0,
  golden tool speed 12.0 → 18.0.
- **Deepslate is tougher for weak tools** — wooden & stone tools mine deepslate
  and its ores slowly **and drop nothing**.
- **No cheating iron with stone** — wooden & stone tools get **no iron-ore
  drops** (they can still break the block, just without a drop).

These nerfs to wood/stone are meant to give **copper a real place** — it keeps full
durability and mines iron ore and deepslate normally, becoming the natural step
between stone and iron instead of being skipped.

**Configuration** — everything is set in `config.yml`: repair percentages, rename
cost, per-tier durability and mining speed, and an arbitrary list of mining rules.
Apply changes live with `/tools_armor_repair_overhaul reload`.

**Requirements** — Paper 1.21.11, Java 21. Drop the jar into `plugins/`.

**Commands**
- `/tools_armor_repair_overhaul reload` — reload the config.
- `/tools_armor_repair_overhaul debug_break` — debug helper.
- Permission: `toolsarmorrepairoverhaul.debug` (default: op).

**Build** — `mvn -DskipTests clean package` → `target/ToolsArmorRepairOverhaul-<version>.jar`.

---

## Русский

**Что делает**

1. **Дешёвая устойчивая починка и переименование в наковальне.** Починка предмета
   его материалом стоит немного опыта по фиксированной цене (без роста от «штрафа
   за работу»), а переименование всегда дёшево — и всё это **без** изменения
   стоимости зачарований. Насколько чинит одна единица материала — настраивается
   отдельно по предмету и материалу.

2. **Ребаланс инструментов.** Переопределяет **прочность**, **скорость копания** и
   **правила добычи** ванильных инструментов (например, делает блок медленным для
   копания и без дропа для инструментов ниже нужного тира). Всё это настраивается,
   ничего не зашито в код. Значения применяются к предметам через их компоненты —
   событийно и идемпотентно, поэтому нет потиковой нагрузки и не нужен датапак.

**Что включено по умолчанию** (всё настраивается, это лишь стартовый баланс):

- **Более щедрая починка** — одна единица материала восстанавливает намного больше
  ванильных 25%: 50–75% для инструментов, 40–60% для брони, а переименование стоит
  фиксированный **1 уровень**.
- **Деревянные и каменные инструменты более хрупкие** — прочность снижена до 24 и
  64 (было 59 / 131).
- **Камень копает медленнее, золото — намного быстрее** — скорость каменного
  инструмента 4.0 → 3.0, золотого 12.0 → 18.0.
- **Deepslate прочнее для слабых инструментов** — деревянные и каменные
  инструменты копают deepslate и его руды медленно **и без дропа**.
- **Железо не добыть камнем** — с деревянных и каменных инструментов **не падает
  железная руда** (сам блок сломать можно, но без дропа).

Эти ослабления дерева/камня нужны, чтобы дать **меди реальное место** — у неё полная
прочность, она нормально копает железную руду и deepslate и становится естественным
шагом между камнем и железом, а не пропускается.

**Настройка** — всё задаётся в `config.yml`: проценты починки, цена переименования,
прочность и скорость копания по тирам, а также список правил добычи произвольной
длины. Применить изменения на лету: `/tools_armor_repair_overhaul reload`.

**Требования** — Paper 1.21.11, Java 21. Положить jar в `plugins/`.

**Команды**
- `/tools_armor_repair_overhaul reload` — перезагрузить конфиг.
- `/tools_armor_repair_overhaul debug_break` — отладочная утилита.
- Право: `toolsarmorrepairoverhaul.debug` (по умолчанию: op).

**Сборка** — `mvn -DskipTests clean package` → `target/ToolsArmorRepairOverhaul-<version>.jar`.
