# AGENTS.md — Hisba project architecture and rules

This file is the **single source of truth** for the project's rules. Every developer or AI agent
working on this project must read this file before writing code and follow it.

---

## 0. Core rule: everything gets documented

Every **rule, module and feature** added to the project is documented in this file:

- **What** was done — which module or feature was added;
- **How** it works — the flow: request → controller → service → repository → database;
- **Why** it was done this way — the reason for the decision and why alternatives were not chosen.

When code changes, this file is updated **in the same change**. An undocumented feature is
considered unfinished.

> **Why:** as the project grows, the answer to "why was this done this way?" must live in the
> documentation, not only in the code. This lets a new person (or agent) understand the project
> quickly without breaking existing decisions.

---

## 1. Tech stack

| Technology | Version | Purpose |
|---|---|---|
| Java | 21 | Main language |
| Spring Boot | 4.2.0 | Application framework |
| Spring Web MVC | — | REST API |
| Spring Data JPA | — | Database access (ORM) |
| PostgreSQL | — | Main database |
| Flyway (`spring-boot-starter-flyway`) | — | Versioned schema migrations (`src/main/resources/db/migration`) |
| Lombok | — | Reduce boilerplate (getters/setters, constructors) |
| Maven | wrapper (`mvnw`) | Build tool |
| Apache Kafka (Spring for Apache Kafka) | — | Receiving scraped data from hisba-crawler |
| springdoc-openapi (`springdoc-openapi-starter-webmvc-ui`) | 3.2.1 | OpenAPI 3 spec + Swagger UI for the REST API |

---

## 2. Architecture: feature-based packages

Code is split by **feature (topic)**, not by **technical layer** (`controller/`, `service/`...).
Each feature — for example `student` — has its own package, and inside it each layer lives in
its own folder.

### 2.1. Package structure

```
src/main/java/main/example/hisba_main/
├── HisbaMainApplication.java
│
├── student/                     ← feature (example)
│   ├── entity/
│   │   └── Student.java
│   ├── dto/
│   │   ├── StudentCreateRequest.java
│   │   ├── StudentUpdateRequest.java
│   │   └── StudentResponse.java
│   ├── controller/
│   │   └── StudentController.java
│   ├── repository/
│   │   └── StudentRepository.java
│   ├── mapper/
│   │   └── StudentMapper.java           ← DTO → Entity (@Component)
│   └── service/
│       ├── StudentService.java          ← interface
│       └── impl/
│           └── StudentServiceImpl.java  ← implementation (@Service)
│
├── <other_feature>/             ← every new feature follows the same template
│   ├── entity/
│   ├── dto/
│   ├── controller/
│   ├── repository/
│   ├── mapper/
│   └── service/
│       └── impl/
│
└── common/                      ← only code shared by several features
    (e.g. BaseEntity, global exception handler, common response)
```

> `student` is only an **example**. Real features are added based on project requirements and
> listed in section 6.

> **Why feature-based:** all code for one feature lives in one place. Adding or changing a
> feature means working inside a single folder. The structure stays organized as the project
> grows, and a feature can easily be extracted into a separate module later if needed.

### 2.2. Purpose of each folder

| Folder | Contents | Rules |
|---|---|---|
| `entity/` | JPA entities (`@Entity`) — database tables | Data and mapping only. No business logic. Never **returned** outside the service layer. |
| `dto/` | Request and Response objects | The API communicates only through DTOs. Validation annotations live here. |
| `controller/` | REST endpoints (`@RestController`) | HTTP only: accept the request, call the service, return the response. **No** business logic. |
| `repository/` | Spring Data JPA interfaces | Database access only. Used only by its own feature's service. |
| `service/` | Service **interfaces** | The contract other code depends on. No annotations, no logic. |
| `service/impl/` | Service **implementations** (`@Service`) | All rules and calculations live here. Transactions (`@Transactional`) belong to this layer. |
| `mapper/` | `<Feature>Mapper` (`@Component`) | DTO → Entity (`toEntity`). The **only** place where the feature's entity is instantiated (`new Site()` etc.). Pure field mapping and normalization (trim, defaults, enum mapping); no repository calls, no saving. |

### 2.3. Request flow

```
HTTP request
   │
   ▼
Controller  ── accepts the Request DTO, validates it
   │
   ▼
Service     ── applies business rules, converts DTO ↔ Entity
   │
   ▼
Repository  ── reads from / writes to the database
   │
   ▼
PostgreSQL
```

The response travels back the same way: Entity → (in Service) Response DTO → Controller → HTTP response.

---

## 3. Rules between layers

1. **Controller → Service → Repository** — this direction only. A controller never calls a
   repository directly.
   *Why:* so business rules cannot be bypassed and live in one place.
2. **Entities never leave the API.** Only Response DTOs are returned to clients.
   *Why:* so the internal database structure (sensitive fields, lazy relations) does not leak
   into the API, and changing the database does not break the API.
3. **Features talk to each other through services.** If `student` needs data from another
   feature, it calls that feature's **service**, not its repository.
   *Why:* each feature owns its own data, and boundaries stay intact.
4. **Only truly shared code goes into `common/`** — code used by at least two features.
   *Why:* so `common` does not turn into a dumping ground.
5. **Dependency injection via constructor only** (`@RequiredArgsConstructor` + `private final`).
   No `@Autowired` on fields.
   *Why:* dependencies are explicit, fields are immutable, and testing is easier.
6. **Every service = interface + implementation.** `service/<Feature>Service` is the interface,
   `service/impl/<Feature>ServiceImpl implements <Feature>Service` is the `@Service`.
   Everyone (controllers, consumers, other services) injects and calls the **interface**, never the `Impl`.
   *Why:* callers depend on a contract, not on details; implementations can change or be mocked
   in tests without touching callers.
7. **A table's create (save) methods live only in its own service.** `brand` rows are created only
   by `BrandService`, `product` rows only by `ProductService`, `products_price_history` rows only by
   `ProductPriceHistoryService`, and so on. Any other place that needs to create one injects that
   service (`@RequiredArgsConstructor` + `private final`) and calls its method.
   A service **never** uses another feature's repository to create (or read) its rows.
   *Why:* all creation rules (validation, defaults, duplicate checks, logging) live in one place
   and cannot be bypassed.
8. **Every database create/write method:** annotated `@Transactional`, the write is wrapped in
   `try/catch`, success is logged (`log.info` with the new id and key fields) and failure is logged
   (`log.error` with key fields + exception) and **re-thrown**.
   Use `saveAndFlush` so constraint errors happen inside the `try`.
   *Why:* every write is traceable in logs; re-throwing keeps the transaction rollback and lets the
   Kafka error handler retry — swallowing the exception would hide lost data.
9. **No comments in code** (no `//`, `/* */`, Javadoc, `TODO`) unless the project owner explicitly
   asks for a comment in a specific place. Explanations ("what / how / why") go into this file.
   *Why:* one place for documentation; comments in code go stale.
10. **Work with DTOs and mappers; never build another feature's objects.**
    - A feature's entity is created **only** by its own `mapper/<Feature>Mapper.toEntity(dto, ...)`,
      called **only** from its own `ServiceImpl`.
    - Callers (other services, ingestion, controllers) pass the **DTO they already have** straight to
      the owning service's method, e.g. `siteService.create(message.site())`. They never instantiate
      that feature's entity **or** fill a request DTO field-by-field for it.
    - Extra values that are not in the DTO (our FK ids, `scrapedAt`) are passed as method parameters:
      `productService.create(siteId, productDto, scrapedAt)`.
    *Why:* building objects is one feature's knowledge; if callers assemble them, the same mapping is
    copied in many places and drifts. One mapper per feature = one place to change.

---

## 4. Naming conventions

| Item | Pattern | Example |
|---|---|---|
| Feature package | lowercase, singular | `student` |
| Entity | `<Feature>` | `Student` |
| Repository | `<Feature>Repository` | `StudentRepository` |
| Service interface | `service/<Feature>Service` | `StudentService` |
| Service implementation | `service/impl/<Feature>ServiceImpl` | `StudentServiceImpl` |
| Controller | `<Feature>Controller` | `StudentController` |
| Create request | `<Feature>CreateRequest` | `StudentCreateRequest` |
| Update request | `<Feature>UpdateRequest` | `StudentUpdateRequest` |
| Response | `<Feature>Response` | `StudentResponse` |
| REST path | `/api/<feature>s` (plural) | `/api/students` |
| Mapper | `mapper/<Feature>Mapper`, method `toEntity` | `StudentMapper.toEntity(dto)` |
| Kafka message DTO | `<Source><Thing>Message` (Java `record`) | `CrawlerProductMessage` |
| Kafka listener | `<Source><Thing>Consumer` in `consumer/` | `CrawlerProductConsumer` |

---

## 5. How to add a new feature

1. Create the `<feature>/` package inside `main.example.hisba_main`.
2. Inside it, create the `entity/`, `dto/`, `controller/`, `repository/`, `service/`, `service/impl/` folders.
3. Write code in this order: Entity → Repository → DTOs → Mapper → Service interface → ServiceImpl → Controller.
4. Document the feature in **section 6 of this file**: what it does, its endpoints, its business
   rules, and why it was built this way.

---

## 6. Features (modules)

> Every new feature is added here using the template below.

<!--
### <feature>
- **Purpose:** ...
- **Entity and fields:** ...
- **Endpoints:**
  | Method | Path | What it does |
  |---|---|---|
- **Business rules:** ... (for each one: why)
- **Relations to other features:** ...
-->

> **Current status:** entities of `site`, `brand`, `product`, `productpricehistory` are defined
> (based on the hisba-crawler message, see `ingestion`). Endpoints and service logic are still TBD.

### common entity conventions (`common/entity/`)
- **`BaseEntity`** (`@MappedSuperclass`) — every entity extends it:
  - `id` — `UUID`, generated by Hibernate `@UuidGenerator(style = VERSION_7)`.
  - `created_at`, `updated_at` — `Instant`, filled by `@CreationTimestamp` / `@UpdateTimestamp`.
  *Why UUID:* ids are not guessable/enumerable through the API, are generated without a DB
  round-trip, and stay unique if data is ever merged from several sources.
  *Why v7 (not random v4):* v7 is time-ordered, so primary-key index inserts are sequential;
  random v4 fragments the B-tree on large tables such as `products_price_history`.
  *Why a base class:* identical id/audit columns in every table, written once (used by all features, rule 3.4).
- **Money:** `numeric(19,2)` (`BigDecimal`); discount: `numeric(5,2)`; currency: ISO 4217 `varchar(3)`.
- **Relations:** `@ManyToOne(fetch = LAZY)` only; no `@OneToMany` collections on the "one" side.
  *Why:* avoids accidentally loading thousands of price rows; history is queried through its repository.
- **Cross-feature entity references** (e.g. `Product.brand`) are allowed at the JPA level; reading
  and writing *another* feature's data still goes through that feature's service (rule 3.3).

### site
- **Package:** `main.example.hisba_main.site` · **Table:** `sites` · **Base path:** `/api/sites`
- **Purpose:** a marketplace / web shop scraped by hisba-crawler (message `site`).
- **Entity and fields:**
  | Field | Column | Type | Notes |
  |---|---|---|---|
  | code | `code` | varchar(64), not null, **unique** | stable crawler id, e.g. `openshop` |
  | name | `name` | varchar(255), not null | e.g. `OpenShop` |
  | url | `url` | varchar(2048) | site home page |
  | logoUrl | `logo_url` | varchar(2048), nullable | site logo (message `site.logoUrl`), shown in the frontend sidebar |
- **Why a separate table:** the same site appears in every message; storing it once normalizes the
  data, and `(site, externalId)` becomes the product's natural key.
- **Relation:** `Product` → `Site` is `@ManyToOne(fetch = LAZY)`, column `products.site_id`
  (one site has many products). `Site` has no `@OneToMany` back-reference.
- **Mapper:** `SiteMapper.toEntity(SiteCreateRequest)` — trims `code`/`name`; empty name → `code`; `logoUrl` trimmed, blank → `null`.
- **Service:** `SiteService.findIdByCode(code)` (trimmed), `SiteService.create(SiteCreateRequest)` → new UUID
  (name falls back to `code` when the message has no name, because `name` is not null),
  `SiteService.getReference(id)` for setting the FK from `ProductService`,
  `SiteService.findAll()` → `List<SiteResponse>` (read-only).
- **Response DTO:** `SiteResponse` — Java `record { id, name, logoUrl }`. Only what the frontend sidebar needs now;
  fields are added when a screen needs them.
- **Endpoints:**
  | Method | Path | Response | Purpose |
  |---|---|---|---|
  | `GET` | `/api/sites` | `200` `SiteResponse[]` | all sites in the DB, sorted by name (case-insensitive) — the "Marketplace'lar" sidebar section |
  | `GET` | `/api/sites/{siteId}/brands` | `200` `BrandResponse[]` | brands that have at least one product on this site, sorted by `normalized_name`; unknown site → `[]` |
  Example: `[{"id":"0193…","name":"Idea","logoUrl":"https://idea.uz/images/logo.svg"}]`. Empty DB → `[]`; no logo → `"logoUrl": null`.
- **How:** `SiteController.findAll` → `SiteService.findAll` → `SiteRepository.findAllResponses()` — a JPQL
  constructor projection `select new …SiteResponse(s.id, s.name, s.logoUrl) from Site s order by lower(s.name)`.
  *Why a projection:* only two columns are selected and no `Site` entity is loaded into the persistence context;
  the entity never leaves the service layer (rule 3.2).
  *Why no pagination:* the number of marketplaces is small (tens); the sidebar shows them all at once.
  If it grows, switch to `Page<SiteResponse>`.
  *Why sorted on the DB side:* the order is stable for the UI without sorting in Java or on the frontend.
- **Brands of a site — how:** `SiteController.findBrands` → `ProductService.findBrandsBySiteId` →
  `ProductRepository.findBrandsBySiteId` — `select new BrandResponse(b.id, b.name, b.imageUrl) from Brand b
  where exists (select 1 from Product p where p.brand = b and p.site.id = :siteId) order by b.normalizedName`.
  *Why from `products`, not a `site_brands` table:* `products` already has `site_id` and `brand_id`, so the pair
  is derived data. A separate link table would be a copy that can drift (a deleted product or a changed brand
  would leave a stale link) and costs an extra lookup + insert per message. A link table is only worth it when
  the pair itself carries data (per-site brand image, first/last seen on the site).
  *Why `exists` and not `distinct`:* each brand is returned once without de-duplicating all product rows, and
  PostgreSQL rejects `ORDER BY` on a column not in a `SELECT DISTINCT` list.
  *Why in `ProductService`:* the query reads `products`, which the `product` feature owns (rules 3.1, 3.3);
  `SiteController` calls that service, never the repository.

### brand
- **Package:** `main.example.hisba_main.brand` · **Table:** `brands` · **Base path:** `/api/brands`
- **Purpose:** product brand shared across all sites (message `product.brand`).
- **Entity and fields:**
  | Field | Column | Type | Notes |
  |---|---|---|---|
  | name | `name` | varchar(255), not null | display name as first seen, e.g. `Zalman` |
  | normalizedName | `normalized_name` | varchar(255), not null, **unique** | trimmed + lower-cased, e.g. `zalman` |
  | imageUrl | `image_url` | varchar(2048), nullable | brand logo (message `product.brandImageUrl`), as first seen |
- **Why `normalized_name`:** different sites write `Zalman`, `ZALMAN`, ` zalman `; they must be one
  brand, so lookups and upserts use the normalized form while `name` keeps a display value.
- **Mapper:** `BrandMapper.toEntity(String name, String imageUrl)` — `imageUrl` trimmed, blank → `null`; `name` = trimmed, inner whitespace collapsed to one space;
  `normalizedName` = the same, lower-cased (`Locale.ROOT`). `BrandMapper.normalize(name)` is reused for lookups.
  *Why a `String`, not a DTO:* the crawler sends the brand as a plain string (`product.brand`), so ingestion
  passes exactly what it has (rule 3.10) instead of building a `BrandCreateRequest`.
- **Service:** `BrandService.findIdByName(name)` (looks up by `normalized_name`), `BrandService.create(name, imageUrl)`
  → new UUID (`saveAndFlush` + try/catch + log, rule 3.8), `BrandService.getReference(id)` for setting the FK
  from `ProductService`.
- **Response DTO:** `BrandResponse` — Java `record { id, name, imageUrl }`.
- **Which sites sell a brand:** derived from `products` (`site_id` + `brand_id`), no separate table — see
  `GET /api/sites/{siteId}/brands` in `site`.
- **Endpoints:** *TBD*

### product
- **Package:** `main.example.hisba_main.product` · **Table:** `products` · **Base path:** `/api/products`
- **Purpose:** one product offer on one site (message `product`). **Product information only — no
  price fields.** All price data (amount, old amount, discount, currency, availability) lives in
  `products_price_history`.
- **Entity and fields:**
  | Field | Column | Type | Notes |
  |---|---|---|---|
  | site | `site_id` | FK → `sites`, not null | |
  | externalId | `external_id` | varchar(128), not null | id on the source site |
  | name | `name` | varchar(1024), not null | marketplace titles are long |
  | model | `model` | varchar(255) | |
  | brand | `brand_id` | FK → `brands`, **nullable**, `@ManyToOne(fetch = LAZY, optional = true)` | not every site reports a brand; one brand has many products |
  | category | `category` | varchar(255), indexed | site-specific category name |
  | url | `url` | varchar(2048) | |
  | imageUrl | `image_url` | varchar(2048) | |
  | attributes | `attributes` | **jsonb** | free-form site attributes (`Map<String,String>`) |
  | firstScrapedAt | `first_scraped_at` | timestamptz, not null | `scrapedAt` of the message that created the product (first time the crawler saw it) |
  | lastScrapedAt | `last_scraped_at` | timestamp | last time the crawler saw it |
- **Constraints:** unique `(site_id, external_id)`; indexes on `brand_id`, `(site_id, brand_id)` (`idx_products_site_brand`, serves "brands of a site"), `category`.
  *Why:* `(site, externalId)` is the natural key for upsert; the same message re-sent must update,
  not duplicate.
- **Why no price fields on `products`:** one source of truth for prices. A copy on `products` would
  have to be kept in sync with history and could drift. The current price = the newest
  `products_price_history` row of the product (served by unique key `(product_id, scraped_at)`).
- **Why `category` is a string (not a table) for now:** category names are site-specific and in
  different languages; a unified category tree needs a separate mapping decision.
- **Why `attributes` is jsonb:** each site sends different keys; a fixed column set is impossible.
- **Mapper:** `ProductMapper.toEntity(ProductCreateRequest, Site, Brand, scrapedAt)` — trims
  `externalId`/`name`, sets `brand` (may be `null`), copies `attributes` (null → empty), sets
  `firstScrapedAt = lastScrapedAt = scrapedAt` and `normalizedUrl = normalizeUrl(url)`. `normalizeUrl` and
  `normalizeModel` are also used by lookup and search, so stored and requested values are normalized by the same code.
- **Why `first_scraped_at` (not `created_at`) for "new products":** `created_at` is when *we* inserted the row; after a
  DB reset and a Kafka replay every product would look new today. `first_scraped_at` comes from the message, so
  "added in the period" means "first seen by the crawler in the period". Added 2026-11-28; existing rows were
  backfilled with `min(products_price_history.scraped_at)` (fallback `last_scraped_at`, `created_at`) and then
  set `NOT NULL`.
- **Service:** `ProductService.findIdBySiteIdAndExternalId(siteId, externalId)`,
  `ProductService.create(siteId, brandId, ProductCreateRequest, scrapedAt)` → new UUID (site set via
  `SiteService.getReference`, brand via `BrandService.getReference` when `brandId != null` — never their repositories), `ProductService.getReference(id)` for
  `ProductPriceHistoryService`, `ProductService.findBrandsBySiteId(siteId)` → `List<BrandResponse>` (read-only, used by
  `GET /api/sites/{siteId}/brands`).
- **Statistics (read-only, used by the site dashboard):**
  - `ProductService.countProducts(siteId, from, to)` → `ProductCountStats { total, added }` — products with
    `first_scraped_at < to`; `added` = those with `first_scraped_at >= from`.
  - `ProductService.countBrands(siteId, from, to)` → `BrandCountStats { total, added }` — distinct non-null brands of
    those products; a brand is `added` when its earliest product on this site was first seen in `[from, to)`
    (so "new brand" is per site, not global).
  - Native queries in `ProductRepository` with interface projection `CountStatsView` (quoted camelCase aliases
    `"total"`, `"added"`); the service converts the view into the record DTO.
- **`normalized_url`** (`varchar(2048)`, index `idx_products_site_normalized_url (site_id, normalized_url)`) — the product
  URL in comparable form, set by `ProductMapper.normalizeUrl` on create: scheme (`http`/`https`/`//`), `www.`, user info,
  default ports `:80`/`:443`, `#fragment`, trailing `/` and an empty `?` are removed; the host is lower-cased; path case
  and query are kept. `http://WWW.idea.uz/product/123/` = `https://idea.uz/product/123` → `idea.uz/product/123`.
  *Why a stored column (not computed in SQL):* one Java implementation is applied to both sides (stored URL and the
  QR URL), and the lookup is an indexed equality. Added 2026-11-29; existing rows were backfilled once with
  `update products set normalized_url = nullif(rtrim(regexp_replace(regexp_replace(trim(url), '#.*$', ''),
  '^[a-zA-Z][a-zA-Z0-9+.-]*://(www\.)?', ''), '/'), '') where normalized_url is null and url is not null`
  (all existing URLs were `https://idea.uz/...` with lower-case hosts, so this matches the Java rule).
- **Response DTO:** `ProductResponse` — Java `record { id, siteCode, siteName, name, brand, model, category, url,
  imageUrl }`; `siteCode`/`siteName` from `sites`, `brand` = `brands.name` (nullable). Built by JPQL constructor
  projections (`join p.site`, `left join p.brand`) — no entity is loaded or returned.
  *Why `category` is included:* hisba-ai decides the legal exception categories from it.
- **Endpoints** (consumers: frontend and hisba-ai; no authentication yet — internal network):
  | Method | Path | Request | Response |
  |---|---|---|---|
  | `GET` | `/api/products/{id}` | — | `200` `ProductResponse`; unknown → `404` |
  | `GET` | `/api/products/lookup` | `siteCode` (required), `url`, `externalId` (at least one) | `200` `ProductResponse`; unknown site or product → `404`; neither `url` nor `externalId` → `400` |
  | `POST` | `/api/products/search` | `ProductSearchRequest { siteCode, brand, model, name, limit }` | `200` `ProductSearchResult[] { product, score }`, best first, at most `limit`; nothing → `[]` |
- **Lookup (QR) — how:** `ProductController.lookup` → `ProductService.lookup` → site by `SiteService.findIdByCode` →
  `externalId` (exact, trimmed) first; if it is absent or not found and `url` is given → `normalized_url` equality on
  that site (if several rows share a URL, the most recently scraped wins).
  *Why `externalId` first:* it is the site's own unique id, so it cannot match the wrong product.
- **Search — how:** `ProductController.search` → `ProductSearchService.search` (`ProductSearchServiceImpl`) →
  `ProductRepository.findSearchCandidates` (native SQL) → score in Java → sort → `limit`.
  - `limit`: `null` → 5; outside `1..50` → `400`. `siteCode` given → only that site (unknown code → `[]`), otherwise
    all sites. No `model` and no `name` → `[]` without a query (brand alone is not a match).
  - **Model key:** upper-case, without spaces, `-`, `/`, `.` (`ProductMapper.normalizeModel`; the SQL uses the same
    `upper(regexp_replace(x, '[\s./-]', '', 'g'))`). `WW70T4020EE` = `ww70t-4020ee`.
  - **Model match levels (SQL `modelMatch`):** `3` exact = product model key equals the requested key; `2` in name = a
    word of the product name (split on spaces and `,;()"«»`) has the same key — for sites whose `model` field is empty or
    junk (e.g. `METALLICHISKIY CHAYNIK`, real model `VL-9201` only in the title); `1` partial = one key contains the
    other (both at least 4 characters) or the name key contains the model key (`DEH-S1250` ↔ `DEH-S1250UB`); `0` none.
  - **Name similarity:** PostgreSQL `pg_trgm` `similarity(name, :name)`; a row without a model match is a candidate only
    when it is `>= 0.3`. At most 100 candidates (ordered by match level, then similarity) are scored.
  - **Brand:** the requested brand is resolved with `BrandService.findIdByName` (same normalization as brands) and
    compared by id in Java: `SAME` (+0.08), `UNKNOWN` (no brand requested or product has no brand, ±0), `DIFFERENT`
    (−0.30; also when the requested brand does not exist in our DB and the product has a brand).
  - **Score (0..1, 2 decimals):** model score = base (exact 0.90, in name 0.85, partial 0.70) + brand + 0.02 × name
    similarity; name score = 0.6 × similarity (−0.30 if brand is different), capped at 0.6; score = the larger one.
    | Case | Score |
    |---|---|
    | model exact + same brand | 0.98 – 1.0 |
    | model exact, brand unknown | 0.90 |
    | model in name + same brand / brand unknown | 0.93 / 0.85 |
    | model partial + same brand / brand unknown | 0.78 / 0.70 |
    | model exact, different brand | 0.60 |
    | name only | 0 – 0.6 |
    Results with score `0` are dropped; equal scores keep the SQL order.
  *Why scores matter:* hisba-ai auto-selects a product only when its score is `>= 0.85` and at least 0.1 above the
  second one; otherwise the user chooses from the list. So only model evidence can reach 0.85, a different brand pushes
  a model match below it, and two variants with the same model (e.g. `i15` black/blue) tie and are shown to the user.
  *Why candidates in SQL and the score in Java:* SQL narrows thousands of rows to a few matches; the score rules are
  plain Java and unit-tested (`ProductSearchServiceImplTest`) without a database.
  *Why a separate `ProductSearchService`:* the matching/scoring rules are the only real logic in the product API and
  change independently from reads and creation in `ProductService`; it stays inside the `product` feature.
  *Limitation:* the candidate query evaluates every product of the site (no trigram index yet); fine for thousands of
  rows. With much larger data, add GIN `gin_trgm_ops` expression indexes and use the `%` operator in the filter.
- **`pg_trgm`** is created by `src/main/resources/db/extensions.sql` (`create extension if not exists pg_trgm`), run by
  Spring SQL init on every start (`spring.sql.init.mode` / `DB_INIT_MODE`, default `always`). The DB user needs the right
  to create extensions; if not, a DBA creates it once and `DB_INIT_MODE=never` is set.
- **Tests:** `ProductNormalizationTest` (URL and model keys), `ProductSearchServiceImplTest` (score table, brand match,
  limit, empty cases), `ProductMapperTest`. SQL verified against PostgreSQL with real data (exact, partial, model in name,
  name-only, Cyrillic names).

### productpricehistory
- **Package:** `main.example.hisba_main.productpricehistory` · **Table:** `products_price_history`
  · **Base path:** `/api/product-price-history`
- **Purpose:** append-only history of product prices (message `price` + `scrapedAt`). The only
  place where price data is stored.
- **Relation:** `ProductPriceHistory` → `Product` is **`@ManyToOne(fetch = LAZY)`**, column
  `product_id` (one product has many price rows). `Product` has no `@OneToMany` back-reference;
  a product's history is read via `ProductPriceHistoryRepository` (see relations convention above).
- **`Availability`** enum (`productpricehistory/entity/`) — `IN_STOCK`, `OUT_OF_STOCK`, `PRE_ORDER`,
  `UNKNOWN`, stored as `STRING`. Raw crawler strings are mapped in `ingestion`; unrecognized → `UNKNOWN`.
  *Why enum:* every site spells it differently; filters and analytics need one vocabulary.
  *Why `STRING`:* reordering constants cannot silently corrupt stored data (unlike `ORDINAL`).
  *Why here, not `common/`:* only this feature uses it (rule 3.4).
- **Entity and fields:**
  | Field | Column | Type | Notes |
  |---|---|---|---|
  | product | `product_id` | FK → `products`, not null | |
  | amount | `amount` | numeric(19,2), not null | |
  | oldAmount | `old_amount` | numeric(19,2) | "crossed-out" price |
  | discountPercent | `discount_percent` | numeric(5,2) | |
  | currency | `currency` | varchar(3), not null | |
  | availability | `availability` | varchar(32), not null | `Availability` |
  | scrapedAt | `scraped_at` | timestamp, not null | when the crawler observed the price |
- **Constraints:** **unique** `(product_id, scraped_at)`.
  *Why:* Kafka delivers at-least-once — the same message can arrive twice. One product has one price
  per observation moment, so a replay must not create a duplicate row. The same key also serves
  the main query "price history of one product ordered by time".
- **`scraped_at`** = date **and** time taken from the Kafka message `scrapedAt` (UTC `Instant`).
  It is never replaced by "now": a message without `scrapedAt` is rejected.
- **Money accuracy rules (must not be off by even 1 so'm):**
  1. Money is **always `BigDecimal`** — never `double`/`float`, anywhere (DTO, entity, calculations).
     *Why:* binary floating point cannot represent most decimal values exactly.
  2. Compare money with **`compareTo`**, never `equals`.
     *Why:* `new BigDecimal("100").equals(new BigDecimal("100.00"))` is `false`; "price changed?"
     checks would create false history rows.
  3. **Never round or truncate** incoming money. Values with more than 2 decimal places, `<= 0`,
     or too large for `numeric(19,2)` are **rejected** (message skipped with a warning) in
     `CrawlerProductIngestionServiceImpl.validatePrice`.
     *Why:* PostgreSQL silently rounds `1126000.555` → `1126000.56` on insert; a refused message is
     visible in logs, a silently changed price is not.
  4. Prices arrive as JSON strings and are parsed straight into `BigDecimal` (no intermediate double).
     Formatted strings like `"1 126 000"` fail parsing and are skipped — never misread.
  5. **Database CHECK constraints** (`@Table(check = ...)`): `amount > 0`,
     `old_amount IS NULL OR old_amount > 0`, `discount_percent BETWEEN 0 AND 100`.
     *Why:* the last line of defence — even buggy code cannot store an impossible price.
  6. `currency` must be a 3-letter upper-case ISO 4217 code; amounts are stored in the currency the
     site shows, with no conversion.
  Covered by `CrawlerPriceValidationTest`.
- **Why `scraped_at` in addition to `created_at`:** `created_at` is when *we* saved the row; Kafka lag
  or replays can make that differ from when the price was actually observed.
- **Mapper:** `ProductPriceHistoryMapper.toEntity(ProductPriceHistoryCreateRequest, Product, scrapedAt)`
  — copies money values unchanged (no rounding), maps raw `availability` string → `Availability`
  (`toAvailability`): trimmed, lower-cased, spaces/hyphens → `_`; `in_stock`/`instock`/`available` →
  `IN_STOCK`; `out_of_stock`/`outofstock`/`unavailable`/`sold_out` → `OUT_OF_STOCK`;
  `pre_order`/`preorder` → `PRE_ORDER`; anything else → `UNKNOWN`.
- **Service:** `ProductPriceHistoryService.create(productId, ProductPriceHistoryCreateRequest, scrapedAt)`
  — appends one row for `productId` (our DB id). Every observation is recorded (not only changes). Idempotent: if a
  row with the same `(productId, scrapedAt)` exists, nothing is saved and `false` is returned.
  The product FK is set via `ProductService.getReference()` (no extra SELECT, no foreign repository).
  Saved with `saveAndFlush` inside `try/catch`: success → `log.info`, failure → `log.error` + re-throw (rule 3.8).
- **Chart response DTOs** (Java `record`s, for the frontend line chart):
  - `ProductPriceHistoryChartResponse { productId, currency, from, to, series }` — one product, one currency,
    time window `[from, to]` (UTC `Instant`, ISO-8601).
  - `ProductPriceHistorySeries { id, name, points }` — one line on the chart = one site (`id` = site UUID,
    `name` = site name).
  - `ProductPriceHistoryPoint { at, amount }` — serialized as a JSON **array** `["2026-11-01T08:00:00Z", 1299000]`
    (`@JsonFormat(shape = ARRAY)` + `@JsonPropertyOrder({"at", "amount"})`). `amount = null` means a gap
    (e.g. out of stock) — the chart breaks the line there instead of drawing a fake price.
  *Why tuples:* chart libraries (ECharts etc.) take `[x, y]` pairs directly; the payload is smaller than
  `{ "at": ..., "amount": ... }` objects for long histories.
  *Why `record`:* response DTOs are immutable read models; records give constructor, accessors, `equals`/`toString`
  without Lombok.
  *Why `BigDecimal` for `amount`:* money rule 1 — never `double`, even in responses.
  *Why one `currency` at the top level:* all series of one chart must be comparable; mixing currencies on one axis
  would be misleading.
- **Statistics (read-only, used by the site dashboard; all scoped to one site via `products.site_id`):**
  - **Discount of one observation** (same SQL expression in every query): `discount_percent` when `> 0`; otherwise
    `(old_amount - amount) * 100 / old_amount` when `old_amount > amount`; otherwise `null` = **not on sale**.
    *Why:* some sites send only a percent, others only a crossed-out price; both mean "on sale".
  - `getPriceSnapshot(siteId, at)` → `PriceSnapshotStats { pricedProducts, onSaleProducts, averageDiscountPercent,
    outOfStockProducts }` — for every product, its **latest** row with `scraped_at < at`
    (`LATERAL … ORDER BY scraped_at DESC LIMIT 1`, served by unique index `(product_id, scraped_at)`);
    average discount is over on-sale products only (`null` if none); out of stock = latest `availability = OUT_OF_STOCK`.
  - `countPriceChanges(siteId, from, to)` → `PriceChangeStats { up, down, total() }` — every row in `[from, to)`
    whose `amount` differs from the previous row of the same product (`LAG`); the previous row may be before
    `from` (the last row before `from` is added per product), so the first observation in the period is compared
    too. A product's first-ever row is not a change. Equal amounts are not counted.
  - `getDailyPromotions(siteId, from, to, zone)` → `List<DailyPromotionStats { date, observedProducts,
    onSaleProducts, averageDiscountPercent }>` — per local day (`scraped_at AT TIME ZONE zone`), the **last
    observation of each product that day**; days without observations are not returned (filled by the caller).
    *Why the day is computed once in a CTE:* a bind parameter used twice is two different parameters for
    PostgreSQL, so `DISTINCT ON (… :zone …)` and `ORDER BY (… :zone …)` would not match (error 42P10).
  - *Why native SQL:* `LATERAL`, `LAG`, `DISTINCT ON`, `FILTER` and `AT TIME ZONE` are PostgreSQL features that
    keep each metric a single query; doing this in Java would load all history rows.
  - *Why these queries live here even though they join `products`:* the data being analysed is price history,
    which this feature owns; joining `products` only filters by site. No other feature's repository is called
    (rule 3.3).
  - Projections `PriceSnapshotView`, `PriceChangeView`, `DailyPromotionView` (quoted camelCase aliases) →
    converted to the records above in `ProductPriceHistoryServiceImpl`.
- **Endpoints:**
  | Method | Path | Query | Response |
  |---|---|---|---|
  | `GET` | `/api/product-price-history/{productId}` | `from`, `to` — required UTC ISO-8601 instants, inclusive `[from, to]` | `200` `ProductPriceHistoryResponse`; unknown product → `404`; missing/invalid param or `from > to` → `400` |
  Response: `{ "productId": "…", "points": [ { "scrapedAt": "2026-11-10T22:00:00Z", "amount": 3000000.00,
  "oldAmount": 5000000.00, "discountPercent": 40.00, "currency": "UZS", "availability": "IN_STOCK" } ] }`;
  no rows in the window → `"points": []`.
- **How:** `ProductPriceHistoryController.getHistory` → `ProductPriceHistoryService.getHistory` → `ProductService.existsById`
  (404 check through the owning service) → `ProductPriceHistoryRepository.findItems` — JPQL constructor projection into
  `ProductPriceHistoryItem` record, `order by scrapedAt` (served by unique index `(product_id, scraped_at)`).
  *Why every observation (not only changes):* hisba-ai (legal price check) measures how complete the history is by
  the number of observed days, and ignores prices on `OUT_OF_STOCK` days — so each row and its `availability` are needed.
  *Why `oldAmount` is returned:* it is the site's own "crossed-out price" claim, checked against the real history.
  *Why `from`/`to` are required:* the caller always knows its window (usually 120 days); no hidden default.
  *Why money values are returned unchanged:* `BigDecimal` straight from `numeric(19,2)` (money rule 3 — never rounded).

### ingestion
- **Package:** `main.example.hisba_main.ingestion`
- **Purpose:** receives products scraped by **hisba-crawler** from Kafka and (later) normalizes
  them into `site`, `brand`, `product` and `productpricehistory`.
- **Folders:** `dto/`, `consumer/`, `service/` (+ `impl/`), `config/` — no `entity/`, `repository/` or
  `controller/`, because this feature owns no tables and exposes no HTTP API.
  *Why:* `consumer/` is the Kafka counterpart of `controller/` (transport only, no business
  logic); `config/` holds Kafka-specific beans. Storage belongs to the target features (rule 3.3).
- **Topic:** `hisba.kafka.topics.crawler-products` (env `KAFKA_TOPIC_CRAWLER_PRODUCTS`,
  default `product-crawler`). Group id: `KAFKA_CONSUMER_GROUP` (default `hisba-main`).
  Broker: `KAFKA_BOOTSTRAP_SERVERS` (default `localhost:9092`).
- **Message (schemaVersion 1):** `CrawlerProductMessage { schemaVersion, scrapedAt, site, product, price }`.
  The nested parts are deserialized **directly into the owning features' create DTOs**:
  - `site` → `site.dto.SiteCreateRequest { code, name, url, logoUrl }`
  - `product` → `product.dto.ProductCreateRequest { externalId, name, model, brand, brandImageUrl, category, url, imageUrl, attributes }`
  - `price` → `productpricehistory.dto.ProductPriceHistoryCreateRequest { amount, oldAmount, discountPercent, currency, availability }`
  *Why:* ingestion can hand each part straight to the owning service (rule 3.10) — no intermediate
  `Crawler*` copies and no field-by-field rebuilding in ingestion.
- **Flow:** Kafka record (String) → `CrawlerProductConsumer` parses JSON with Spring's `JsonMapper`
  → `CrawlerProductIngestionService.ingest()` (impl: `CrawlerProductIngestionServiceImpl`) (one transaction):
  1. validate the message (schemaVersion, `site.code`, `product.externalId`, `product.name`,
     `scrapedAt`, price);
  2. `siteService.findIdByCode(site.code)` → not found → `siteService.create(message.site())`;
  3. `productService.findIdBySiteIdAndExternalId(siteId, externalId)` → found → `productService.update(...)` (brand resolved first);
     not found →
     a. brand: `product.brand` blank → `brandId = null`; otherwise `brandService.findIdByName(brand)` → not found →
        `brandService.create(brand, product.brandImageUrl)`;
     b. `productService.create(siteId, brandId, message.product(), message.scrapedAt())` (linked via `Product.site`
        and `Product.brand`);
  4. no `price` in the message → stop (site/product are kept, no history row);
  5. `productPriceHistoryService.create(productId, message.price(), message.scrapedAt())`.
  Ingestion only validates and orchestrates — it creates **no** entities and **no** request DTOs.

  | Situation | What is created |
  |---|---|
  | site ✗, product ✗ | site → brand (if new) → product → price history |
  | site ✓, product ✗ | brand (if new) → product → price history |
  | site ✓, product ✓ | product refreshed + price history |

  Each create lives in its own service (rule 3.7); ingestion only orchestrates.
  The whole message is one transaction: if any step fails, nothing from that message is saved,
  and the Kafka error handler retries it.
- **Why find-then-create is safe under concurrency:** if two consumers create the same site/product
  at once, the unique key (`sites.code`, `products(site_id, external_id)`) rejects the second insert;
  the error is logged and re-thrown, the transaction rolls back, and on retry the row is found.
- **Existing products are updated on every message** (`ProductService.update(productId, brandId, dto, scrapedAt)`,
  field rules in `ProductMapper.applyUpdate`): `name` (trimmed), `model`, `category`, `imageUrl`, `url` (+ `normalizedUrl`),
  brand (resolved/created like for new products) and `attributes` are overwritten when the message has a non-blank value that
  differs; `lastScrapedAt` moves forward. A blank or missing value never wipes a stored one; nothing is written if nothing
  changed except `lastScrapedAt`; a message **older than `lastScrapedAt`** (Kafka replay) is skipped. `firstScrapedAt` never changes.
  *Why:* otherwise renamed products, new URLs/images and "last seen" stayed frozen at the first crawl.
- **Not done yet:** existing sites and brands are not updated — `logoUrl` / `imageUrl` are saved only when the row is created.
  `product.brandImageUrl` is used only for the brand and is not stored on `products`.
- **Why the product is matched by `(site, externalId)` and not by `model`:** `externalId` is the
  site's own unique id of the item; `model` (e.g. `Z10 DS`) repeats across colours/variants, may be
  empty, and is written differently by sites — matching on it could attach a price to the wrong product.
- **Availability mapping** lives in `ProductPriceHistoryMapper.toAvailability` (see `productpricehistory`).
- **Business rules:**
  - Messages with `schemaVersion != 1` are logged and skipped.
    *Why:* the crawler may evolve its format; unknown versions must not corrupt data.
  - Messages without `site.code` or `product.externalId` are skipped.
    *Why:* `(site.code, externalId)` is the natural key of an offer; without it upsert is impossible.
  - Prices are `BigDecimal` (the crawler sends them as strings) and are validated before saving;
    invalid prices skip the whole message. See "Money accuracy rules" in `productpricehistory`.
    *Why:* money must never be stored as floating point or silently rounded.
  - Unknown JSON fields are ignored (`@JsonIgnoreProperties(ignoreUnknown = true)`).
    *Why:* the crawler can add fields without breaking this consumer.
- **Error handling:** `DefaultErrorHandler` retries a failed record 2 times with 1s delay, then
  logs and skips it. JSON parse errors (`JacksonException`) are not retried.
  *Why:* transient failures (e.g. DB down) deserve retries; malformed JSON never succeeds and
  would otherwise block the partition. A dead-letter topic can replace "log and skip" later.
- **Why values are deserialized as String and parsed in the consumer:** parsing errors stay
  inside the listener, where the error handler can classify them, instead of failing inside
  the Kafka deserializer; no type headers are needed from the crawler.
- **Relations to other features:** calls `SiteService`, `ProductService`,
  `ProductPriceHistoryService`, `BrandService` — never their repositories.
- **Tests:** `CrawlerProductIngestionServiceImplTest` (flow), `CrawlerPriceValidationTest` (money), `SiteMapperTest`, `BrandMapperTest`, `ProductMapperTest`, `ProductPriceHistoryMapperTest`.

### site dashboard (part of the `site` feature)
- **Package:** `main.example.hisba_main.site` · **Base path:** `/api/sites/{siteId}/dashboard`
- **Purpose:** the dashboard of one marketplace (cards + "Aksiya dinamikasi" chart), built only from that site's
  products and price history.
- **Where the code lives:** endpoints in `SiteController`; `site/service/SiteDashboardService` +
  `impl/SiteDashboardServiceImpl`; `site/service/DashboardPeriodResolver` + `impl/DashboardPeriodResolverImpl`;
  DTOs `SiteDashboardResponse` (cards + chart, nested records) and `DashboardPeriod` in `site/dto/`;
  `DashboardProperties` + `DashboardConfig` in `site/config/`.
  *Why inside `site`, not a separate feature:* the dashboard is a view of one site — it has no tables of its own,
  so it belongs to the feature it describes (decided by the project owner: do not split such things into new features).
  *Why `SiteDashboardService` is a separate service class (not methods on `SiteService`):* it needs
  `ProductService` and `ProductPriceHistoryService`, and `ProductServiceImpl` already depends on `SiteService`;
  putting the dashboard into `SiteServiceImpl` would create a circular bean dependency
  (`SiteService → ProductService → SiteService`), which Spring Boot rejects at startup.
- **Endpoints:**
  | Method | Path | Query | Response |
  |---|---|---|---|
  | `GET` | `/api/sites/{siteId}/dashboard` | `from`, `to` (ISO date, optional) | `200` `SiteDashboardResponse` |
  Unknown site → `404`; `from > to`, period longer than `max-period-days`, or a malformed date/UUID → `400`
  (`ProblemDetail`, see "Error handling").
  *Why one endpoint (cards + chart together):* the page shows both for the same site and period, so the frontend
  makes one request and both widgets always use the same period; all metrics run in one read-only transaction.
- **Period (`DashboardPeriodResolver` → `DashboardPeriod { from, to, zone }`):** `from`/`to` are **inclusive local
  dates** in `hisba.dashboard.zone` (default `Asia/Tashkent`). Default `to` = today, default `from` =
  `to - (default-period-days - 1)` (30 days). Queries use `[start, end)` = `[from 00:00, to+1 00:00)` in that zone.
  *Why local dates, not instants:* the UI works in days ("29 okt – 28 noy"); a Tashkent day must not be cut at UTC
  midnight (05:00 local). *Why a `Clock` bean (`common/config/ClockConfig`):* "today" is testable with a fixed clock.
  Settings: `hisba.dashboard.zone` / `DASHBOARD_ZONE`, `default-period-days` / `DASHBOARD_DEFAULT_PERIOD_DAYS` (30),
  `max-period-days` / `DASHBOARD_MAX_PERIOD_DAYS` (366) — `DashboardProperties` record, registered by `DashboardConfig`.
- **Cards — each card is one metric from its owning service; `SiteDashboardServiceImpl` only combines them:**
  | Card (UI) | JSON | Source | Rule |
  |---|---|---|---|
  | Jami mahsulotlar / +N yangi | `products { total, added }` | `ProductService.countProducts` | first seen before `end` / within the period |
  | Hozir aksiyada / % assortimentdan | `onSale { count, sharePercent }` | `getPriceSnapshot(end)` | latest observation is on sale; share = count / `products.total` |
  | O'rtacha chegirma / ±pp | `averageDiscount { percent, changePp }` | `getPriceSnapshot(end)` and `getPriceSnapshot(start)` | average over on-sale products (0 if none); `changePp` = now − at period start, `null` if there was no price data at the start |
  | Narx o'zgarishlari / ↑ ↓ | `priceChanges { total, up, down }` | `countPriceChanges(start, end)` | see `productpricehistory` |
  | Mavjud emas / % stokda yo'q | `outOfStock { count, sharePercent }` | `getPriceSnapshot(end)` | latest availability `OUT_OF_STOCK`; share = count / `products.total` |
  | Brendlar / +N yangi brend | `brands { total, added }` | `ProductService.countBrands` | brands of the site's products / first seen on this site in the period |
  Percentages: `BigDecimal`, 1 decimal, `HALF_UP` (display values, not money). Shares use `products.total` as the
  denominator so "6,8% assortimentdan" is relative to the whole assortment.
  The whole dashboard runs in one read-only transaction.
- **Chart (`promotions` array in the same response):** one `PromotionDay` per day of the period (missing days are filled with
  `observedProducts = 0, onSaleProducts = 0, averageDiscountPercent = null`), from `getDailyPromotions`:
  `{ "date": "2026-11-23", "observedProducts": 12480, "onSaleProducts": 1284, "averageDiscountPercent": 27.0 }`.
  *Why `observedProducts`:* a day with no crawl and a day with no promotions both have `onSaleProducts = 0`; the
  frontend can tell them apart (e.g. show a gap instead of a zero bar). Labels like "Black Friday" are frontend-only.
  *Limitation:* a day counts only products the crawler actually observed that day (no carry-forward); if the
  crawler skips a day, that day is empty rather than estimated.
- **Example response:**
  `{"siteId":"…","from":"2026-10-30","to":"2026-11-28","zone":"Asia/Tashkent","products":{"total":12480,"added":312},
  "onSale":{"count":846,"sharePercent":6.8},"averageDiscount":{"percent":18.4,"changePp":3.1},
  "priceChanges":{"total":3217,"up":1904,"down":1313},"outOfStock":{"count":1052,"sharePercent":8.4},
  "brands":{"total":214,"added":5},
  "promotions":[{"date":"2026-10-30","observedProducts":12100,"onSaleProducts":640,"averageDiscountPercent":15.2}, …]}`
- **Tests:** `SiteDashboardServiceImplTest` (cards + chart in one response, percentages, missing days, 404),
  `DashboardPeriodResolverImplTest` (defaults, time zone bounds, validation). SQL verified against PostgreSQL.

### API key authentication (`common/security/`)
- **What:** `ApiKeyFilter` (registered by `ApiKeyConfig`) requires header `X-API-Key` on every `/api/**` request when the env
  `INTERNAL_API_KEY` (`hisba.security.api-key`) is set; wrong or missing → `401` `ProblemDetail`.
- **Unset or blank → the API stays open**, so current local flows keep working. Swagger UI (`/swagger-ui.html`),
  `/v3/api-docs` and CORS preflight (`OPTIONS`) are never blocked. The key is compared in constant time and never logged.
- **Callers:** hisba-ai sends the header when it has `INTERNAL_API_KEY`. A browser frontend (hisba-erp) calling hisba-main directly
  would be rejected once the key is set; give it the key through its own server side or leave the key unset for that deployment.
- **Why a plain servlet filter (no Spring Security):** one shared secret between services is all that is needed now; Spring
  Security would add a login model and CORS/CSRF coupling (see the CORS note) for no benefit yet.
- **Tests:** `ApiKeyFilterTest` (open when unset, 401 on missing/wrong key, accepted with the key, swagger/docs/OPTIONS reachable).

### checkresult
- **Package:** `main.example.hisba_main.checkresult` · **Table:** `check_results` (migration V2) · **Base path:** `/api/check-results`
- **Purpose:** stores every discount check hisba-ai performed (audit trail, review queue for `needsReview`, quality evals).
- **Endpoints:**
  | Method | Path | What it does |
  |---|---|---|
  | `POST` | `/api/check-results` | store one check → `201` `CheckResultResponse`; invalid body → `400` |
  | `GET` | `/api/check-results/{id}` | one check; unknown → `404` |
  | `GET` | `/api/check-results` | newest first (`checkedAt`); filters `verdict`, `productId`, `siteCode`; `page` (0-based), `size` (1..100, default 20) |
- **Request (camelCase, sent by hisba-ai; money/percents are decimal strings, times ISO-8601 UTC):**
  `{ source, verdict, siteCode, productId, currency, claim, analysis, rules, extraction, needsReview, imageSha256, checkedAt }`.
  Required: `source` and `verdict` (lower-case codes such as `photo`, `insufficient_data`) and `checkedAt`. `currency` is 3 letters
  (upper-cased), `imageSha256` is 64 hex chars (lower-cased); unknown JSON fields are ignored.
- **Storage:** `source`, `verdict`, `site_code`, `product_id`, `currency`, `needs_review`, `image_sha256`, `checked_at` are columns
  (indexed by time, product, verdict); `claim`, `analysis`, `rules` (with the calculation `facts`), `extraction` are **jsonb**, stored as sent.
  *Why jsonb:* the evidence shape belongs to hisba-ai and evolves (new rules); a column per fact would need a migration each time.
  *Why `product_id` has no foreign key:* a check must be kept even if the product row is later removed.
  The photo itself is never stored, only its hash. No keys or secrets are in the contract.
- **Tests:** `CheckResultServiceImplTest` (faithful storage, optional parts, validation, paging). Verified end to end against PostgreSQL.

### Error handling (`common/exception/`)
- **What:** `NotFoundException` → `404`, `BadRequestException` → `400`, `MethodArgumentTypeMismatchException`
  (bad UUID/date in the URL) → `400`, `MissingServletRequestParameterException` (required query param missing) → `400`,
  `HttpMessageNotReadableException` (missing or malformed JSON body) → `400`; handled by `GlobalExceptionHandler` (`@RestControllerAdvice`) and returned as
  RFC 9457 `ProblemDetail` (`{"title","status","detail"}`).
- **Why:** services signal business errors with plain exceptions (no HTTP types in services); one handler maps them
  to HTTP for all controllers (rule 3.4). Unhandled exceptions still become `500`.

### API documentation (Swagger / OpenAPI)
- **What:** springdoc-openapi generates the OpenAPI 3 spec from controllers and serves Swagger UI.
  - Swagger UI: `/swagger-ui.html` · OpenAPI JSON: `/v3/api-docs` (configured under `springdoc:` in `application.yaml`).
  - `common/config/OpenApiConfig` defines the `OpenAPI` bean (title `Hisba Main API`, version `v1`).
- **How:** every `@RestController` is picked up automatically. Controllers describe themselves with
  annotations, not code comments (rule 3.9): `@Tag(name = "...")` on the class, `@Operation(summary = "...")`
  on each endpoint; request/response DTOs appear as schemas.
- **Why springdoc:** it is the maintained OpenAPI library for Spring Boot (springfox is abandoned and does not
  support Boot 3+); version 3.2.1 is built against Spring Boot 4.2.0. The UI lets the frontend and testers
  call endpoints without Postman collections, and the spec can generate clients.
- **Why in `common/config`:** API docs cover all features (rule 3.4).

### Database configuration (`application.yaml` → `spring.datasource`, `spring.jpa`)
- **What:** PostgreSQL connection and JPA/Hibernate settings.
- **How:** every value comes from an environment variable with a local-dev default:
  | Env | Default | Purpose |
  |---|---|---|
  | `DB_URL` | `jdbc:postgresql://localhost:5432/hisba` | JDBC URL |
  | `DB_USERNAME` / `DB_PASSWORD` | `postgres` / `postgres` | credentials |
  | `DB_POOL_MAX_SIZE` / `DB_POOL_MIN_IDLE` | `10` / `2` | HikariCP pool (`hisba-main-pool`) |
  | `JPA_DDL_AUTO` | `validate` | Hibernate only checks that entities match the schema; Flyway owns the schema |
  | `FLYWAY_ENABLED` | `true` | run migrations on start |
  | `JPA_SHOW_SQL` | `false` | log SQL statements |
- **Why env variables:** real passwords never live in git; each environment (dev, docker, prod) sets its own.
- **Migrations (Flyway):** `src/main/resources/db/migration/V<n>__<name>.sql`, applied in order on start.
  - `V1__baseline_schema.sql` reproduces the schema Hibernate generated (tables, constraints, indexes, `pg_trgm`).
    It was checked by diffing a database created from it against the compose database: identical except the textual
    form of one CHECK cast. `V2__check_results.sql` adds `check_results`.
  - **Existing databases** (created by `ddl-auto=update`, with data) have no Flyway history: `baseline-on-migrate=true`
    with `baseline-version=1` marks them as already at V1 on first start, runs only newer migrations, and touches no data.
    A **new** database runs V1 from scratch. `pg_trgm` needs the DB user to be allowed to create extensions
    (or a DBA creates it once; V1 uses `if not exists`). The old `db/extensions.sql` and `DB_INIT_MODE` are gone.
  - **Rule:** never edit an applied migration; add `V<next>__...sql`. Entity changes without a migration fail startup
    (`ddl-auto=validate`), which is the point. `JPA_DDL_AUTO=update` is still possible for throwaway local databases.
  *Why:* `update` never drops/changes columns and cannot be reviewed or rolled back safely on real data.
- **Why `open-in-view: false`:** lazy relations must be loaded inside the service transaction; keeping the session
  open during JSON rendering hides N+1 queries and holds DB connections for the whole HTTP request.
- **Why `jdbc.time_zone: UTC`:** `scraped_at`, `created_at`, `updated_at` are `Instant`s; storing them in UTC keeps
  them independent of the server's time zone.
- **Why `batch_size` + `order_inserts/updates`:** price history is write-heavy; batching reduces round-trips.

### CORS (`common/config/CorsConfig`)
- **What:** allows the frontend (dev server on port `8000`) to call the REST API from the browser.
- **How:** `CorsConfig implements WebMvcConfigurer` → `addCorsMappings` on `/api/**`: origins from
  `hisba.cors.allowed-origins` (env `CORS_ALLOWED_ORIGINS`, comma-separated; default `http://localhost:8000`,
  `http://127.0.0.1:8000`, `http://192.168.56.1:8000`, `http://192.168.0.108:8000`, `http://172.18.176.1:8000`),
  methods `GET/POST/PUT/PATCH/DELETE/OPTIONS`, all headers, credentials allowed, preflight cached 1 hour.
- **Why an explicit origin list (not `*`):** `allowCredentials(true)` is not allowed together with `*`, and a
  wildcard would let any site call the API from a user's browser.
- **Why configurable via env:** LAN IPs of dev machines change and production has a different domain; no code
  change or rebuild is needed to add an origin.
- **Why `WebMvcConfigurer`, not `@CrossOrigin` on controllers:** one place for all controllers; there is no
  Spring Security yet (if it is added, CORS must also be enabled in its filter chain via `http.cors()`).
- **Why only `/api/**`:** Swagger UI and `/v3/api-docs` are served from the same origin and do not need CORS.

### Conventions applied in the skeletons
- **Service implementations** (`*ServiceImpl`) use class-level `@Transactional(readOnly = true)`; write methods will override it
  with `@Transactional`.
  *Why:* reads are the default and get read-only optimizations; writes must opt in explicitly.
- **Controllers and services** receive dependencies through `@RequiredArgsConstructor` +
  `private final` fields (rule 3.5).
- **Entities** use Lombok `@Getter`, `@Setter` and `@NoArgsConstructor`, not `@Data`.
  *Why:* `@Data` generates `equals`/`hashCode`/`toString` over all fields, which breaks with
  JPA lazy relations and Hibernate proxies.
- **Multi-word feature packages** are written as one lowercase word (`productpricehistory`),
  and multi-word URL paths use kebab-case (`/api/product-price-history`).
  *Why:* Java package convention avoids underscores and capitals; kebab-case is the REST convention.
  "History" stays singular in the path because it is an uncountable noun.

---

## 7. Decision log

> Every significant architecture decision is recorded here with a date.

| Date | Decision | Why |
|---|---|---|
| 2026-11-27 | Feature-based package structure (`<feature>/{entity,dto,controller,repository,service}`) | All code for one feature lives in one place; structure stays organized as the project grows |
| 2026-11-27 | Every rule and feature is documented in `AGENTS.md` as "what / how / why" | Decisions and logic are documented so new developers or agents understand them quickly |
| 2026-11-27 | `AGENTS.md` is written in English | Project documentation language standard |
| 2026-11-27 | Created skeletons for `product`, `brand`, `productpricehistory` features | First three tables of the project; fields will be defined later |
| 2026-11-27 | ~~Entity primary keys are `Long id` with `GenerationType.IDENTITY`~~ (superseded below) | Simple, maps to PostgreSQL identity columns; can be revisited when fields are defined |
| 2026-11-27 | Kafka (`spring-boot-starter-kafka`) added; `ingestion` feature consumes hisba-crawler products | The crawler publishes scraped products to Kafka; ingestion is decoupled from scraping |
| 2026-11-27 | Kafka values deserialized as String, parsed to DTO in the listener; JSON errors not retried | Error handler can classify parse errors; poison messages don't block the partition |
| 2026-11-27 | Primary keys switched to `UUID` v7 via `common/entity/BaseEntity` (+ `created_at`/`updated_at`) | Non-enumerable ids, no DB round-trip; v7 is time-ordered so indexes don't fragment |
| 2026-11-27 | Entities defined from the crawler message; new `site` feature added | Normalization: site and brand stored once; product unique by `(site, externalId)` |
| 2026-11-27 | ~~Latest price duplicated on `products`~~ (superseded below) | — |
| 2026-11-27 | `products` holds product info only; all price data only in `products_price_history` (`@ManyToOne` → `Product`) | Single source of truth for prices, no sync/drift between two copies |
| 2026-11-27 | Money: `BigDecimal` + `compareTo`, no rounding (reject instead), DB CHECK constraints | A price must never be off by even 1 so'm; wrong data is refused visibly, not stored silently |
| 2026-11-27 | Ingestion flow: site by code → product by `(site, externalId)` → append price history; unknown site/product skipped for now | Existing products only get new price rows; creation of new products is a separate next step |
| 2026-11-27 | `products_price_history` unique `(product_id, scraped_at)` + exists-check; `scraped_at` from Kafka, never "now" | Kafka at-least-once delivery must not duplicate rows; history shows real observation time |
| 2026-11-27 | Services split into interface (`service/`) + implementation (`service/impl/*Impl`); callers inject the interface | Callers depend on a contract; implementations can change or be mocked |
| 2026-11-27 | Create methods only in the table's own service; other code injects that service | Creation rules live in one place and cannot be bypassed via a foreign repository |
| 2026-11-27 | DB writes: `@Transactional` + `try/catch` + `log.info`/`log.error` + re-throw, `saveAndFlush` | Every write traceable in logs; rollback and Kafka retry still work |
| 2026-11-27 | No comments in code unless the owner asks; all explanations go to `AGENTS.md`; existing comments removed | One place for documentation; code comments go stale |
| 2026-11-27 | Ingestion creates missing site and product (each via its own service), then price history; existing site+product → only price history | Every crawler message is stored; creation rules stay in the owning service |
| 2026-11-27 | `mapper/<Feature>Mapper` (DTO → Entity) per feature; callers pass DTOs to the owning service; Kafka message parts deserialize into feature create DTOs (`Crawler*` sub-DTOs removed) | Object construction lives in one place per feature; ingestion creates nothing itself |
| 2026-11-27 | Brand linked on product creation: `BrandService.findIdByName` (by `normalized_name`) → `create(name)`; blank brand → `null`; `ProductService.create(siteId, brandId, ...)` | One brand row per spelling-insensitive name across all sites; creation stays in `BrandService` |
| 2026-11-28 | Price chart response DTOs as records: `ProductPriceHistoryChartResponse` → `ProductPriceHistorySeries` (per site) → `ProductPriceHistoryPoint` serialized as `[at, amount]` | Matches the frontend line-chart format directly; `null` amount = gap; money stays `BigDecimal` |
| 2026-11-28 | Crawler message adds `site.logoUrl` and `product.brandImageUrl`; stored as `sites.logo_url` and `brands.image_url` (set on create, blank → null); returned in `SiteResponse.logoUrl` and `BrandResponse.imageUrl` | Frontend sidebar and brand lists show logos; URLs stored as given, images are not downloaded |
| 2026-11-28 | ~~Site ↔ brand many-to-many via join entity `SiteBrand` (table `site_brands`)~~ (superseded below) | Brands must be listed per marketplace; join entity instead of `@ManyToMany` collections keeps the no-collections rule and own-service creation |
| 2026-11-29 | Product API for frontend/hisba-ai: `GET /api/products/{id}`, `GET /api/products/lookup` (QR: `externalId`, then `normalized_url`), `POST /api/products/search` (model key match levels + brand + `pg_trgm` name similarity → 0..1 score); `GET /api/product-price-history/{productId}?from&to` (every observation, ASC); `ProductResponse` record; `products.normalized_url` added and backfilled; `pg_trgm` via SQL init | hisba-ai identifies products by QR/photo and checks the legal price history; scores are tuned to its auto-select rule (≥ 0.85 and 0.1 ahead) so only model evidence auto-selects |
| 2026-11-28 | Dashboard cards and chart merged into one endpoint `GET /api/sites/{siteId}/dashboard` → `SiteDashboardResponse` (old `/summary` and `/promotions` removed) | One request per page; cards and chart always share the same period |
| 2026-11-28 | Site dashboard merged into the `site` feature (endpoints in `SiteController`, `SiteDashboardService` in `site/service`); separate `sitedashboard` package removed | A view of one site belongs to the `site` feature; no new feature packages for things without their own tables |
| 2026-11-28 | Site dashboard (`/api/sites/{siteId}/dashboard/summary` and `/promotions`); each metric is a separate method in its owning service (`ProductService` counts, `ProductPriceHistoryService` snapshot / price changes / daily promotions, native SQL); periods are local dates in `Asia/Tashkent`; `products.first_scraped_at` added and backfilled; `common/exception` + `ProblemDetail`; `Clock` bean | Cards and chart computed in the DB from one site's products; business rules live with the data owner; "new" = first seen by the crawler, not insert time |
| 2026-11-28 | `site_brands` table and `sitebrand` feature removed (table dropped); brands of a site derived from `products` (`exists` query, index `(site_id, brand_id)`); endpoint `GET /api/sites/{siteId}/brands` kept in `SiteController` via `ProductService` | The pair already lives in `products`; a copy can drift and costs an extra insert per message |
| 2026-11-28 | `GET /api/sites` → `SiteResponse` record `{id, name}` via JPQL constructor projection, sorted by name, no pagination | Sidebar "Marketplace'lar" needs all sites; projection loads no entities; site count is small |
| 2026-11-28 | Crawler topic renamed to `product-crawler` (default of `KAFKA_TOPIC_CRAWLER_PRODUCTS`); consumer still reads `${hisba.kafka.topics.crawler-products}` | Matches the topic hisba-crawler publishes to; topic name stays in config, not code |
| 2026-11-28 | PostgreSQL datasource + JPA settings in `application.yaml`, all from env (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, ...); `ddl-auto: update` until migrations exist; `open-in-view: false`; UTC | No secrets in git; schema generated from entities for now; no lazy loading outside services |
| 2026-11-28 | CORS default origins moved from port 6001 to 8000 (frontend dev server port changed) | Default must match where the frontend actually runs |
| 2026-11-28 | CORS via `common/config/CorsConfig` (`WebMvcConfigurer`, `/api/**`), origins from `hisba.cors.allowed-origins` / `CORS_ALLOWED_ORIGINS` (default: frontend dev server on port 6001) | Frontend on another origin can call the API; explicit list is safe with credentials; env-configurable per environment |
| 2026-11-27 | Swagger / OpenAPI via springdoc-openapi 3.2.1 (`/swagger-ui.html`, `/v3/api-docs`); controllers documented with `@Tag`/`@Operation` | Self-documenting REST API matching Spring Boot 4.2; annotations instead of comments |
| 2026-12-02 | Flyway replaces `ddl-auto=update`; V1 = current schema, existing DBs baselined at 1; `ddl-auto=validate`; `extensions.sql` / `DB_INIT_MODE` removed | Reviewable, repeatable schema changes that cannot silently alter data |
| 2026-12-02 | Optional `X-API-Key` filter on `/api/**` from `INTERNAL_API_KEY`; open when unset | Service-to-service protection without breaking local flows; swagger and preflight stay reachable |
| 2026-12-02 | Crawl events update existing products (changed non-blank fields, `lastScrapedAt`); older messages skipped | Products no longer stay frozen at their first crawl; Kafka replays cannot move data backwards |
| 2026-12-02 | `check_results` table + `POST/GET /api/check-results`; evidence stored as jsonb | hisba-ai keeps an audit trail of checks; its evidence format can evolve without migrations |
