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
| Lombok | — | Reduce boilerplate (getters/setters, constructors) |
| Maven | wrapper (`mvnw`) | Build tool |
| Apache Kafka (Spring for Apache Kafka) | — | Receiving scraped data from hisba-crawler; publishing fake discount warnings to hisba-ai (`warning-promotion`) |
| springdoc-openapi (`springdoc-openapi-starter-webmvc-ui`) | 3.2.1 | OpenAPI 3 spec + Swagger UI for the REST API |
| Spring Security + OAuth2 Resource Server | — | JWT authentication (HS256, Nimbus) |
| Spring Boot Validation | — | Bean Validation of request DTOs (`@Valid`) |
| Spring Boot Mail | — | Sending registration codes by SMTP (Gmail) |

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
  `SiteService.findAll()` → `List<SiteResponse>` (read-only), `SiteService.countAll()` (overview card).
- **Response DTO:** `SiteResponse` — Java `record { id, name, logoUrl }`. Only what the frontend sidebar needs now;
  fields are added when a screen needs them.
- **Endpoints:**
  | Method | Path | Response | Purpose |
  |---|---|---|---|
  | `GET` | `/api/sites` | `200` `SiteResponse[]` | all sites in the DB, sorted by name (case-insensitive) — the "Marketplace'lar" sidebar section |
  | `GET` | `/api/sites/overview` | `200` `SitesOverviewResponse` | top cards of the main dashboard (all marketplaces), see "sites overview" |
  | `GET` | `/api/sites/{siteId}/brands` | `200` `BrandResponse[]` | brands that have at least one product on this site, sorted by `normalized_name`; unknown site → `[]` |
  | `GET` | `/api/sites/{siteId}/promotions` | `200` `PromotionPageResponse` | the site page "Aksiyalar" tab: promotions running in the period, see "site promotions and brand stats" |
  | `GET` | `/api/sites/{siteId}/brands/stats` | `200` `SiteBrandStatsResponse` | the site page "Brendlar" tab, see "site promotions and brand stats" |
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
  from `ProductService`, `BrandService.countAll()` (overview card "Brendlar").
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
  `GET /api/sites/{siteId}/brands`), `ProductService.countAll()` (all products of all sites, overview card), `ProductService.findResponsesByIds(ids)` (one query, used by the promotions list), `ProductService.countProductsByBrand(siteId, from, to)` (brand tab).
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
- **Constraints:** **unique** `(product_id, scraped_at)`; index `idx_price_history_scraped_at (scraped_at)`
  (period scans over all sites, e.g. "price changes in the last 24 hours"); index `idx_price_history_created_at (created_at)`
  (time of the last arrival, used by the fake discount cron).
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
  - `countAllPriceChanges(from, to)` — the same rule over **all sites** (overview card). Only products that have a
    row in `[from, to)` are looked at (their last row before `from` is added), so the query reads the period rows via
    index `idx_price_history_scraped_at (scraped_at)` instead of every product.
    *Why a separate query (not `siteId = null`):* an optional filter (`:siteId is null or …`) gives PostgreSQL one
    generic plan for both cases; two plain queries each use the right index.
  - `getPromotionsBySite(at)` → `List<SitePromotionStats { siteId, pricedProducts, onSaleProducts, averageDiscountPercent }>`
    — the snapshot rule above for all sites at once, `GROUP BY products.site_id` (projection `SitePromotionView`); used by
    the overview promotion ranking.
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

### promotions (part of the `productpricehistory` feature)
- **Base path:** `/api/promotions` · **Code:** `productpricehistory/controller/PromotionController`,
  `service/PromotionService` + `impl/PromotionServiceImpl`, DTOs `Promotion*`, `PriceObservation` in `dto/`,
  projections `PromotionView`, `PriceRowOwnerView`.
- **Purpose:** the "Aksiyalar" page (rows of products on sale now) and a details endpoint the "Batafsil" button / hisba-ai
  uses to analyse one promotion.
- **What a promotion is (no table):** a run of **consecutive** price observations of one product that are on sale (same
  rule as everywhere: `discount_percent > 0`, otherwise `old_amount > amount`). It starts at the first on-sale row after a
  not-on-sale row (or the first row ever) and ends at the next not-on-sale row. **Active** = the product's latest
  observation (`scraped_at <= now`) is on sale.
- **Promotion id** = `products_price_history.id` of the row that **started** the run. *Why:* it is stable while the
  promotion lasts (new observations do not change it), unique per promotion (a product's next promotion gets another
  id), and needs no new table. The details endpoint also accepts the id of any row inside the run and returns the run
  (its `id` is always the start row).
- **Endpoints:**
  | Method | Path | Query | Response |
  |---|---|---|---|
  | `GET` | `/api/promotions` | `siteId`, `brandId`, `q` (substring of the product name, case-insensitive), `minDiscount` (0–100), `sort` = `DISCOUNT` (default, desc) / `NEWEST` (start desc) / `PRICE_ASC` / `PRICE_DESC`, `page` (0-based, default 0), `size` (1–100, default 20) | `200` `PromotionPageResponse { items, page, size, totalElements, totalPages }`; invalid paging/discount/sort → `400` |
  | `GET` | `/api/promotions/{promotionId}` | — | `200` `PromotionDetailsResponse`; unknown id or a row that is not on sale → `404` |
- **List item** `PromotionResponse { id, product: ProductResponse, site: SiteResponse, price: PromotionPrice, startedAt, status, endedAt }` (`status` is always `ACTIVE` and `endedAt` `null` in this list; the site promotions tab also returns ended ones),
  `PromotionPrice { scrapedAt, amount, oldAmount, discountPercent, currency, availability }` — the latest observation;
  `discountPercent` is the **effective** discount (site percent, or computed from `oldAmount`, 2 decimals).
- **Details** `PromotionDetailsResponse` (everything the AI needs in one call):
  `id, status (ACTIVE/ENDED), product, site, startedAt, endedAt (null if active), firstPrice, lastPrice,
  duringPromotion { observations, minAmount, maxAmount, minDiscountPercent, maxDiscountPercent },
  lastPriceBeforePromotion (raw row, null if the promotion started with the first observation),
  before30Days / before120Days { from, to, observations, inStockObservations, minAmount, maxAmount, averageAmount },
  history` (every raw observation from `startedAt − 120 days` to the latest, oldest first, `ProductPriceHistoryItem`).
  Window min/max/average ignore `OUT_OF_STOCK` rows (same rule hisba-ai applies); the average is rounded to 2 decimals
  (`HALF_UP`) — it is a statistic, not a stored price.
  *Why these facts:* the main check is whether the claimed `oldAmount` / discount matches the real price before the
  promotion (e.g. `oldAmount` 8 000 000 while the product cost ~3 900 000 for 30 days). The service returns facts only;
  the judgement is hisba-ai's.
- **How (list):** one native query in `ProductPriceHistoryRepository` built from two constant parts
  (`LATEST_ON_SALE`, `PROMOTIONS`): latest row per product (`LATERAL … LIMIT 1`) filtered to on sale + filters; then
  per product the start row = first row after the last not-on-sale row (backward index scan on
  `(product_id, scraped_at)`); `ORDER BY` a `CASE` per sort, tie-break `discount desc, product_id` (stable paging);
  `LIMIT/OFFSET`. `countActivePromotions` uses only `LATEST_ON_SALE`. Product data via
  `ProductService.findResponsesByIds` (one query per page), site data via `SiteService.findAll` (rule 3.3). Measured
  ~65 ms for 795 promotions / 488 460 price rows.
- **How (details):** `findOwnerById` (product + site of the row) → `findObservations(productId)` (all rows of the product,
  ascending) → the run, windows and history are computed in Java (`PromotionServiceImpl`, unit-tested).
  *Why Java:* one product has tens–hundreds of rows; the rules are plain code and testable without a DB.
- *Why inside `productpricehistory`:* a promotion is a view of price history and has no table (no extra feature packages).
  *Why a separate `PromotionService`:* it also needs `SiteService`, and the promotion rules change independently of
  price writes/statistics.
- *Limitation:* a product the crawler stopped seeing keeps its last state (an old on-sale row stays "active"); the item's
  `price.scrapedAt` shows when it was last seen.
- **Tests:** `PromotionServiceImplTest` (run detection from any row, ACTIVE/ENDED, windows, 404, paging and validation).
  Endpoints verified against PostgreSQL (filters, sorts, 400/404).

### fakediscount
- **Package:** `main.example.hisba_main.fakediscount` · **Table:** `fake_discounts` · **Base path:** `/api/fake-discounts`
- **Purpose:** detect **fake discounts** — a site artificially shows a discount (price raised first and then "discounted"
  back, or a crossed-out price that was never charged) — and store the product, the site and the evidence.
- **Unit of detection:** the **start** of a promotion (see "promotions": a run of consecutive on-sale observations; the
  start row id is the promotion id). Only data **before** the start is used, so the result of a start never changes and
  each promotion is evaluated once.
- **Evidence window:** the in-stock observations (`availability != OUT_OF_STOCK`, same currency) in
  `[start − FAKE_DISCOUNT_WINDOW_DAYS, start)` (30 days). Fewer than `FAKE_DISCOUNT_MIN_OBSERVATIONS` (7) → not enough
  evidence, nothing is flagged.
  *Why 30 days and the lowest price:* the common legal reference (e.g. EU Omnibus directive) is "the lowest price in the
  30 days before the discount"; a discount is only real relative to that price.
- **Rules (`FakeDiscountType`, `FakeDiscountDetector`):**
  | Type | Flagged when | Example |
  |---|---|---|
  | `PRICE_RAISED_BEFORE_DISCOUNT` | inside the window the price rose from a low `L` to a peak by ≥ `FAKE_DISCOUNT_MIN_RAISE_PERCENT` (5 %) (largest rise = peak minus the lowest price **before** it), **and** the promotion price ≥ `L × (1 − FAKE_DISCOUNT_RETURN_TOLERANCE_PERCENT/100)` (1 %) | 1 000 000 → raised to 1 500 000 → "−33 %" back to 1 000 000 |
  | `INFLATED_OLD_PRICE` | the claimed old price > highest price of the window × (1 + `FAKE_DISCOUNT_OLD_PRICE_TOLERANCE_PERCENT`/100) (5 %) | crossed-out 8 000 000 while it cost ≤ 3 900 000 for 30 days |
  Claimed old price = `old_amount` when it is above `amount`; otherwise implied from `discount_percent`
  (`amount × 100 / (100 − d)`, 2 decimals).
  *Why tolerances:* small rounding / price noise must not produce findings; all thresholds are env-configurable.
- **One row = one case (no duplicates):** the owner requires that one violation is never stored two or three times.
  - Both rules of one promotion → **one** row with two flags (`price_raised_before_discount`, `inflated_old_price`); the
    API shows them as `types: [...]`.
  - While a product has an **open** case (`status = NEW`), a new detection for a later promotion does **not** add a row:
    the open case gets the latest evidence, `detections_count + 1` and `last_detected_at`; `first_promotion_started_at`
    keeps the first one. *Why:* until an employee handles it, it is the same ongoing violation of the same seller.
  - After the case is `REVIEWED`, a **later** promotion of that product opens a new case.
  - A promotion whose start is not later than the newest promotion already recorded for the product
    (`max(promotion_started_at)`) is skipped, so rescans (startup backfill, daily cron) never re-create reviewed cases.
  - Guarded in the DB too: unique `promotion_id`, and a **partial unique index** `uk_fake_discounts_open_product
    (product_id) where status = 'NEW'` (at most one open case per product) created by `db/fake-discounts.sql`. Hibernate
    annotations cannot express a partial index, so the script is run by Spring SQL init **after** Hibernate DDL
    (`spring.jpa.defer-datasource-initialization: true`). Two concurrent detections of one product: the second insert
    fails, the Kafka message is retried and then updates the open case.
  - 2026-12-02: the first version of the table (one row per rule) was dropped and rebuilt by the backfill (the data is
    derived from price history, nothing was lost).
- **Entity and fields (`fake_discounts`):**
  | Column | Type | Notes |
  |---|---|---|
  | `product_id` / `site_id` | FK → `products` / `sites`, not null | site stored too (owner asked; site-level lists without joining `products`) |
  | `status` | varchar(16) | `FakeDiscountStatus`: `NEW` (default) → `REVIEWED` ("ko'rildi") |
  | `price_raised_before_discount`, `inflated_old_price` | boolean | which rules matched the latest promotion |
  | `promotion_id` | FK → `products_price_history`, not null, unique | start row of the latest detected promotion |
  | `promotion_started_at`, `promotion_amount`, `currency` | | price at that start |
  | `claimed_old_amount`, `claimed_discount_percent` | numeric(19,2) / (5,2) | what the site showed (old price may be implied) |
  | `real_discount_percent` | numeric(9,2) | `(lowest − promotion) / lowest × 100`; negative = promotion price **above** the 30-day lowest |
  | `lowest_price_before`, `highest_price_before`, `observations_before` | | evidence window |
  | `price_before_raise`, `raised_price`, `raise_percent`, `raised_at` | nullable | only when the raise rule matched |
  | `detections_count`, `first_promotion_started_at` | | how many promotions this case covers, and the first one |
  | `detected_at`, `last_detected_at` | timestamptz | case opened / last updated by a detection (`Clock`) |
  | `reviewed_at`, `reviewed_by` (FK → `users`), `review_note` (≤ 2000) | nullable | filled when an employee marks it reviewed |
  Indexes: `(status, last_detected_at)` (the list), `(site_id)`, `(product_id)`. Money values are copied from price
  history unchanged; percents are statistics (2 decimals, `HALF_UP`).
- **When it runs:**
  1. **Real time (ingestion):** after `ProductPriceHistoryService.create` saved a **new** row,
     `FakeDiscountService.checkLatestPromotion(siteId, productId)` loads the product's observations and evaluates the
     latest row if it starts a promotion (same transaction as the message).
  2. **Backfill (`FakeDiscountBackfillRunner`, `ApplicationRunner`):** on start, when `FAKE_DISCOUNT_BACKFILL_ON_STARTUP`
     (default `true`), `scanAll()` streams **all** price history once (`ProductPriceHistoryService.forEachProductObservations`,
     JPQL constructor projection ordered by product, fetch size 2000), evaluates every promotion start, and saves new
     findings in one short transaction per product. Existing findings are skipped. A failure is logged and does not stop
     the application. Measured: 488 460 rows → 3 013 detected promotions → 2 728 cases (one per product) ≈ 8 s from empty, ≈ 4 s when everything is already saved.
     *Why a constructor projection, not an interface projection:* Spring Data interface proxies took ~25 s for 488 k rows;
     records are built directly by Hibernate. *Why one transaction per product:* one big transaction made every
     `saveAndFlush` dirty-check all previously saved findings (70 s).
  3. **Daily cron after the crawl (`fakediscount/scheduler/FakeDiscountScanJob`, `@Scheduled`):** hisba-crawler crawls
     every day by its own cron (`HISBA_SCHEDULER__CRON`, default `0 3 * * *`, `Asia/Tashkent`, APScheduler) and sends the
     results to Kafka gradually (transactional outbox, retried every 60 s with backoff up to 1 h), so its end time is not
     fixed. The job therefore **polls** instead of firing once: `FAKE_DISCOUNT_SCAN_CRON` (default `0 */15 4-11 * * *` =
     every 15 min from 04:00 to 11:45, zone `FAKE_DISCOUNT_SCAN_ZONE`) and runs `scanAll()` **once per local day**, only
     when both are true:
     - price data was received after today's crawl start (`FAKE_DISCOUNT_CRAWLER_START`, default `03:00` — must match the
       crawler's cron), i.e. today's crawl has arrived;
     - nothing was received during the last `FAKE_DISCOUNT_SCAN_QUIET_PERIOD` (30 min), i.e. the crawler has finished.
     "Received" = `max(products_price_history.created_at)` (`ProductPriceHistoryService.findLastReceivedAt`, index
     `idx_price_history_created_at`) — arrival time in our DB, not `scraped_at`, because outbox retries can deliver late.
     The scanned day is kept in memory: after a restart the day may be scanned again (harmless, `scanAll` is idempotent).
     If today's crawl never arrives (crawler down), no scan runs that day (there is nothing new). A failed scan is retried
     on the next tick.
     *Why polling instead of an event from the crawler:* the crawler publishes no "crawl finished" message; polling needs
     no change in hisba-crawler. *Why a daily scan at all when ingestion already checks every row:* it is a safety net for
     rows whose check was missed and runs the whole history with the current thresholds.
     `@EnableScheduling` is in `common/config/SchedulingConfig` (application-wide).
- **Endpoints (employees and the super admin: `hasAnyRole("EMPLOYEE", "ADMIN")` in `SecurityConfig`; no token → `401`, citizen → `403`):**
  | Method | Path | Request | Response |
  |---|---|---|---|
  | `GET` | `/api/fake-discounts` | `status` (`NEW`/`REVIEWED`), `siteId`, `type` (`PRICE_RAISED_BEFORE_DISCOUNT`/`INFLATED_OLD_PRICE`), `page` (0), `size` (1–100, default 20) | `200` `FakeDiscountPageResponse { items, page, size, totalElements, totalPages }`, newest `last_detected_at` first |
  | `GET` | `/api/fake-discounts/{id}` | — | `200` `FakeDiscountResponse`; unknown → `404` |
  | `POST` | `/api/fake-discounts/{id}/review` | optional `{ "note": "…" }` (≤ 2000 chars) | `200` `FakeDiscountResponse` with `status: REVIEWED`; already reviewed → `409`; unknown → `404`; note too long → `400` |
  `FakeDiscountResponse { id, status, types, product: ProductResponse, site: SiteResponse, evidence { promotionId,
  promotionStartedAt, promotionAmount, claimedOldAmount, claimedDiscountPercent, realDiscountPercent, lowestPriceBefore,
  highestPriceBefore, priceBeforeRaise, raisedPrice, raisePercent, raisedAt, observationsBefore, currency },
  detectionsCount, firstPromotionStartedAt, detectedAt, lastDetectedAt, review { reviewedAt, reviewedBy: UserResponse,
  note } | null }`. `evidence.promotionId` can be passed to `GET /api/promotions/{id}` for the full price history.
- **Review — how:** the employee contacts the seller **outside the system**, then calls `/review`; the reviewer is the
  token's `sub` (never sent in the body), the time comes from the `Clock`. *Why `409` on a second review:* the first
  reviewer and time must not be overwritten silently. *Why `POST …/review` (not `PATCH status`):* it is an action with its
  own data (who, when, note), and the status can only move `NEW → REVIEWED`.
- **Warning to hisba-ai ("Xabar yuborish") — `POST /api/fake-discounts/{id}/warning`** (same roles: `EMPLOYEE`, `ADMIN`):
  the button sends only the case id; the backend publishes **everything about the promotion** to Kafka and hisba-ai
  consumes it. Response `202` `WarningSentResponse { messageId, fakeDiscountId, topic, sentAt }`; unknown case → `404`;
  Kafka not reachable / no ack in time → `503` (`ServiceUnavailableException`, nothing was sent).
  - **Topic:** `warning-promotion` (`KAFKA_TOPIC_WARNING_PROMOTION`), created on start by a `NewTopic` bean
    (`fakediscount/config/WarningPromotionKafkaConfig`; Spring's `KafkaAdmin` creates it if missing; partitions
    `KAFKA_TOPIC_WARNING_PROMOTION_PARTITIONS` = 1, replicas `KAFKA_TOPIC_WARNING_PROMOTION_REPLICAS` = 1 — raise replicas
    on a multi-broker cluster). **Key** = fake discount id (all warnings of one case go to the same partition, in order).
    **Value** = JSON string (Spring's `JsonMapper`, the same approach as the crawler consumer: no type headers, any client
    can read it).
  - **Message `WarningPromotionMessage` (schemaVersion 1):** `{ schemaVersion, messageId, sentAt, sentBy: UserResponse,
    fakeDiscount: FakeDiscountResponse (status, types, product, site, evidence, detections, review), promotion:
    PromotionDetailsResponse (status, first/last price, duringPromotion, lastPriceBeforePromotion, before30Days,
    before120Days, history of the last 120 days) }` — the same objects the ERP shows, so hisba-ai needs no further call.
    `messageId` is random per click; consumers deduplicate by it (Kafka delivery is at-least-once).
  - **Producer (`fakediscount/producer/WarningPromotionProducer`):** `KafkaTemplate<String, String>`; the send **waits
    for the broker ack** (`KAFKA_WARNING_PROMOTION_SEND_TIMEOUT`, 15 s) so the API answers `202` only when the message is
    stored. Producer settings (`spring.kafka.producer`): `acks=all`, idempotence on, `delivery.timeout.ms` 10 s,
    `max.block.ms` 5 s (a down broker fails fast instead of hanging the HTTP request).
    *Why synchronous:* the employee must know whether the warning really left; an async send could fail silently.
    *Why `producer/` in `fakediscount` (not a new feature):* the message is built from this feature's case; `producer/` is
    the outgoing counterpart of `ingestion/consumer/`.
  - Nothing is written to the database; sending does not change the case status (the employee still marks it
    `REVIEWED`). Sending again publishes a new message.
  - Verified live: `401` without a token, `202`, `404`; the message was read back from the `warning-promotion` topic
    (key = case id, 10 KB JSON with 46 history rows).
- **Service:** `FakeDiscountService.checkLatestPromotion`, `scanAll`, `sendWarning(id, senderId)`, `record(siteId, productId, FakeDiscountCreateRequest)`
  (creates a case or updates the open one; rule 3.8), `findAll(FakeDiscountFilter)`, `getById`, `markReviewed(id, reviewerId,
  note)` (rule 3.8). Product / site / price row / reviewer via their services (`getReference`, `findResponsesByIds`,
  `findAll`, `UserService.getById`). `FakeDiscountDetector` (pure rules, no DB, at most one finding per promotion) lives in
  `service/impl`. `FakeDiscountMapper`: `toEntity`, `applyDetection` (evidence of a detection), `toResponse`.
- **Shared rule:** `PriceObservation.effectiveDiscountPercent()` / `onSale()` / `inStock()` — the same "on sale" rule as the
  SQL queries, used by promotions and by this detector.
- **Settings:** `FAKE_DISCOUNT_WINDOW_DAYS` (30), `FAKE_DISCOUNT_MIN_OBSERVATIONS` (7), `FAKE_DISCOUNT_MIN_RAISE_PERCENT` (5),
  `FAKE_DISCOUNT_RETURN_TOLERANCE_PERCENT` (1), `FAKE_DISCOUNT_OLD_PRICE_TOLERANCE_PERCENT` (5),
  `FAKE_DISCOUNT_BACKFILL_ON_STARTUP` (`true`), `FAKE_DISCOUNT_SCAN_ENABLED` (`true`), `FAKE_DISCOUNT_SCAN_CRON`
  (`0 */15 4-11 * * *`), `FAKE_DISCOUNT_SCAN_ZONE` (`Asia/Tashkent`), `FAKE_DISCOUNT_CRAWLER_START` (`03:00`),
  `FAKE_DISCOUNT_SCAN_QUIET_PERIOD` (`30m`). `HisbaMainApplicationTests` turns the backfill and the scan off.
- *Not done yet:* changing thresholds does not re-evaluate already saved findings (delete rows and restart to
  rescan); a promotion that starts with the very first observation of a product is never flagged (no evidence).
- **Tests:** `FakeDiscountDetectorTest` (both rules, implied old price, honest discount, too few / out-of-stock evidence,
  only promotion starts, both rules → one finding), `FakeDiscountServiceImplTest` (new case, repeat updates the open case,
  already recorded promotion skipped, review once → `409`, paging, warning message content), `FakeDiscountScanJobTest` (once per day, waits while the crawler sends, waits for today's crawl),
  `CrawlerProductIngestionServiceImplTest` (check after a new row, not after a duplicate). The cron was run live with a
  1-minute schedule: it scanned once and skipped the following ticks. API verified against PostgreSQL: `401` / `403` / list /
  filters / details / review / second review `409`; a restart after a review created no new case.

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
  3. `productService.findIdBySiteIdAndExternalId(siteId, externalId)` → not found →
     a. brand: `product.brand` blank → `brandId = null`; otherwise `brandService.findIdByName(brand)` → not found →
        `brandService.create(brand, product.brandImageUrl)`;
     b. `productService.create(siteId, brandId, message.product(), message.scrapedAt())` (linked via `Product.site`
        and `Product.brand`);
  4. no `price` in the message → stop (site/product are kept, no history row);
  5. `productPriceHistoryService.create(productId, message.price(), message.scrapedAt())`;
  6. a new row was saved (`true`) → `fakeDiscountService.checkLatestPromotion(siteId, productId)` (see `fakediscount`).
  Ingestion only validates and orchestrates — it creates **no** entities and **no** request DTOs.

  | Situation | What is created |
  |---|---|
  | site ✗, product ✗ | site → brand (if new) → product → price history |
  | site ✓, product ✗ | brand (if new) → product → price history |
  | site ✓, product ✓ | **only** price history |

  Each create lives in its own service (rule 3.7); ingestion only orchestrates.
  The whole message is one transaction: if any step fails, nothing from that message is saved,
  and the Kafka error handler retries it.
- **Why find-then-create is safe under concurrency:** if two consumers create the same site/product
  at once, the unique key (`sites.code`, `products(site_id, external_id)`) rejects the second insert;
  the error is logged and re-thrown, the transaction rolls back, and on retry the row is found.
- **Brand is resolved only when a new product is created.** For an existing product the brand is not looked
  up or created.
  *Why:* existing products are not updated yet, so a brand created for them would be an unused row.
- **Not done yet:** existing products are not updated (name/url/brand/`lastScrapedAt` keep their first values);
  existing sites and brands are not updated either — `logoUrl` / `imageUrl` are saved only when the row is created.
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
- **Relations to other features:** calls `SiteService`, `ProductService`, `FakeDiscountService`,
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

### site promotions and brand stats (part of the `site` feature)
- **Purpose:** the "Aksiyalar" and "Brendlar" tabs of one marketplace page. Both use the page's period selector (7 / 30 / 90
  days) with the same `from` / `to` local dates as the site dashboard (`DashboardPeriodResolver`, default last 30 days,
  `Asia/Tashkent`; period `[start, end)`).
- **Endpoints** (public, like the rest of `/api/sites`):
  | Method | Path | Query | Response |
  |---|---|---|---|
  | `GET` | `/api/sites/{siteId}/promotions` | `from`, `to` (ISO dates), `status` (`ACTIVE`/`ENDED`, optional), `brandId`, `q`, `minDiscount`, `sort` (`DISCOUNT` default / `NEWEST` / `PRICE_ASC` / `PRICE_DESC`), `page` (0), `size` (1–100, 20) | `200` `PromotionPageResponse` (same items as `/api/promotions`, with `status` and `endedAt`); unknown site → `404`; invalid period/paging → `400` |
  | `GET` | `/api/sites/{siteId}/brands/stats` | `from`, `to` (ISO dates) | `200` `SiteBrandStatsResponse`; unknown site → `404` |
- **Site promotions — what is returned:** every promotion (run of consecutive on-sale observations, id = start row, see
  "promotions") of the site that was **running at some moment of the period**: it started before the period end and did
  not end before the period start. So a promotion that started before the period and still runs, or ended inside it, is
  included. `status`: `ACTIVE` = still on sale at the period end (`endedAt = null`), `ENDED` = ended inside the period
  (`endedAt` = the first not-on-sale observation). `price` = the last on-sale observation of the run before the period end
  (for an ended promotion: its last promotional price); `discountPercent` is the effective one. `minDiscount` and the
  sorts use that price.
- **Site promotions — how:** `SiteController.findPromotions` → `SiteDashboardService.getPromotions` (site 404 check,
  period) → `PromotionService.findBySite(siteId, start, end, status, filter)` → `ProductPriceHistoryRepository.findSitePromotions`
  (native SQL, constant `SITE_PROMOTIONS`): all rows of the site before `end` get the "on sale" flag and the previous row's
  flag (`LAG`); only the **change rows** (sale starts and sale ends) are kept, and `LEAD` gives each start its end; starts
  overlapping the period are joined to their last on-sale row (`LATERAL … LIMIT 1` on `(product_id, scraped_at)`). The total
  comes from `count(*) over ()` in the same query; `countSitePromotions` runs only for a page after the last one.
  *Why change rows:* grouping every run (also the not-on-sale ones) aggregated ~230 000 groups for OpenShop (~830 ms); with
  change rows only ~14 000 rows are windowed (~300 ms for 284 000 price rows). *Why the whole history and not only the
  period:* a promotion running in the period may have started long before it.
- **Brand stats — what is returned:** `SiteBrandStatsResponse { siteId, from, to, zone, brands: [BrandStats] }`, one item per
  brand that has a product on the site first seen before the period end, sorted by products desc, then name:
  | JSON | Rule |
  |---|---|
  | `brand { id, name, imageUrl }` | the brand |
  | `products { total, added }` | the site's products of the brand first seen before `end` / within the period (`first_scraped_at`) |
  | `onSale { count, sharePercent }` | products whose latest observation before `end` is on sale; share of `products.total` |
  | `averageDiscountPercent` | average effective discount of those on-sale products, 1 decimal, `null` if none |
  | `priceChanges { total, up, down }` | same rule as the dashboard card, per brand |
  | `promotionsStarted` | observations in the period that are on sale while the previous one was not (a new promotion started) |
  | `outOfStock { count, sharePercent }` | latest availability `OUT_OF_STOCK`; share of `products.total` |
  Products without a brand are not listed. Brands without price data get zeros.
- **Brand stats — how:** `SiteDashboardService.getBrandStats` combines three grouped queries, each in its owning service
  (rule 3.3): `ProductService.countProductsByBrand` (`products` joined to `brands` for the name),
  `ProductPriceHistoryService.getBrandPriceSnapshot` (latest row per product, `GROUP BY brand_id`) and
  `getBrandPriceActivity` (period rows + the last row before the period, `LAG` of amount and on-sale flag, `GROUP BY brand_id`).
  Measured: Alif Shop ~0.2 s, OpenShop (246 brands, 284 000 price rows) ~0.5 s.
  *Why one list without paging:* a site has at most a few hundred brands; the tab shows and sorts them all.
  *Why in `site`:* both tabs are views of one site with no table of their own (no new feature packages).
- **Tests:** `PromotionServiceImplTest` (`findBySite`: status from `endedAt`, total from the window, count after the last
  page), `SiteDashboardServiceImplTest` (brand stats combination, order, missing data, 404, period passed through). Verified
  against PostgreSQL: OpenShop 30 days → 5 310 promotions (164 active = the overview ranking), `ENDED` filter, paging past
  the end, `size` 500 → `400`, unknown site → `404`.

### sites overview (part of the `site` feature)
- **Path:** `GET /api/sites/overview` (no parameters) → `200` `SitesOverviewResponse`
- **Purpose:** the four cards at the top of the main dashboard, over **all** marketplaces:
  | Card (UI) | JSON | Source | Rule |
  |---|---|---|---|
  | Kuzatilayotgan mahsulotlar / Barcha marketplace'lar bo'yicha | `products` | `ProductService.countAll()` | all rows of `products` |
  | Marketplace'lar / Ulangan saytlar | `sites` | `SiteService.countAll()` | all rows of `sites` |
  | Brendlar / Aniqlangan brendlar | `brands` | `BrandService.countAll()` | all rows of `brands` (a brand is created only together with a product) |
  | Narx o'zgarishlari / So'nggi 24 soat | `priceChanges { total, up, down, from, to }` | `ProductPriceHistoryService.countAllPriceChanges` | same rule as the site dashboard card, window `[now − 24h, now)` |
  Example: `{"products":11010,"sites":5,"brands":380,"priceChanges":{"total":3773,"up":2918,"down":855,
  "from":"2026-12-01T09:00:00Z","to":"2026-12-02T09:00:00Z"},
  "promotionRanking":[{"rank":1,"siteId":"…","name":"Alif Shop","logoUrl":"https://alifshop.uz/alifshop-logo.png",
  "onSaleProducts":631,"pricedProducts":1800,"sharePercent":35.1,"averageDiscountPercent":14.0}, …]}`.
- **How:** `SiteController.getOverview` → `SiteDashboardService.getOverview` (`SiteDashboardServiceImpl`, one read-only
  transaction) → each number from its owning service (rules 3.1, 3.3). "Now" comes from the `Clock` bean.
- **Why `/api/sites/overview` in the `site` feature:** the cards describe the marketplaces as a whole; no new package
  for a view without its own tables. `SiteDashboardServiceImpl` already depends on the product and price services,
  so no circular bean dependency appears.
- **Why a rolling 24 hours (not "today"):** the card says "So'nggi 24 soat"; a calendar day would show almost nothing
  right after midnight. `from`/`to` are returned (UTC instants) so the frontend knows the exact window.
- **Promotion ranking (`promotionRanking` in the same response):** "Top aksiya qilayotgan saytlar" — every site, ranked:
  `PromotionRank { rank, siteId, name, logoUrl, onSaleProducts, pricedProducts, sharePercent, averageDiscountPercent }`.
  - Data: `ProductPriceHistoryService.getPromotionsBySite(now)` — per site, the **latest** price row of each product
    (same `LATERAL … LIMIT 1` and the same "on sale" discount rule as the site dashboard snapshot), grouped by
    `products.site_id`; site name/logo from `SiteService.findAll()`, joined by id in `SiteDashboardServiceImpl`.
  - Order: `onSaleProducts` desc → `averageDiscountPercent` desc (`null` last) → name (case-insensitive); `rank` = 1..N.
  - `sharePercent` = `onSaleProducts / pricedProducts` (1 decimal, `HALF_UP`); `averageDiscountPercent` = over on-sale
    products only (1 decimal), `null` when nothing is on sale. Sites without any price data are included with zeros.
  *Why rank by on-sale count, not share:* the card answers "who runs the most promotions"; the share and average
  discount are returned so the frontend can show them (or re-sort) without another request.
  *Why the SQL groups by `site_id` and does not join `sites`:* `sites` belongs to the `site` feature; names come
  through `SiteService` (rule 3.3). *Why all sites (no limit):* there are only a few marketplaces.
- **Why plain numbers (no "+N new"):** the cards show only totals; fields are added when the UI needs them.
- **Tests:** `SiteDashboardServiceImplTest.overview_countsAllSitesAndPriceChangesOfLast24Hours`,
  `overview_ranksSitesByProductsOnSale`. SQL verified against
  PostgreSQL (488 460 price rows).

### user
- **Package:** `main.example.hisba_main.user` · **Table:** `users` · **Base paths:** `/api/users`, `/api/employees`
- **Purpose:** accounts of the three kinds of people who use Hisba:
  `CITIZEN` (fuqaro — self-registers by e-mail), `EMPLOYEE` (Raqobat qo'mitasi xodimi — never self-registers, created by
  the super admin) and `ADMIN` (the **one** super admin — created from configuration, manages employees).
- **`Role`** enum (`user/entity/`), stored as `STRING`. *Why one table with a role (not separate tables):* all kinds log
  in the same way and will share permissions later; a role column is enough until their data differs.
  **Adding a `Role` value:** Hibernate created the CHECK constraint `users_role_check` with the values that existed at
  table creation, and `ddl-auto: update` never changes it; `db/users.sql` (Spring SQL init, after Hibernate DDL) drops and
  re-creates it on every start — **add the new value there too**. Without it the first `ADMIN` insert failed.
- **Entity and fields:**
  | Field | Column | Type | Notes |
  |---|---|---|---|
  | email | `email` | varchar(254), not null, **unique** (`uk_users_email`) | trimmed + lower-cased (`common/util/Emails.normalize`) |
  | passwordHash | `password_hash` | varchar(255), not null | `{bcrypt}…` from Spring's `DelegatingPasswordEncoder`; the raw password is never stored or logged |
  | fullName | `full_name` | varchar(255), not null | |
  | role | `role` | varchar(32), not null | `Role` |
  | enabled | `enabled` | boolean, not null | `false` → cannot log in or refresh (set by the employee endpoints) |
- **Mapper:** `UserMapper.toEntity(email, fullName, passwordHash, role)`, `applyUpdate(user, email, fullName, enabled)`,
  `toResponse`, `toDetailsResponse`, `toCredentials`.
- **Service (`UserService`, owner of `users`):** `existsByEmail`, `existsByRole`, `findCredentialsByEmail` →
  `UserCredentials { user, passwordHash, enabled }` (for login only), `findActiveById`, `getById` (404), `findDetailsById`,
  `search(role, q, enabled, page, size)`, `create(email, fullName, passwordHash, role)`, `update(id, email, fullName,
  enabled)` (e-mail taken by another user → `409`), `updatePasswordHash(id, hash)` (writes follow rule 3.8),
  `getReference` (FK for `refresh_tokens`, `fake_discounts.reviewed_by`).
  *Why the service takes a password **hash**:* hashing is an auth concern; `users` only stores what it is given, so a
  pending registration's hash is moved as is and the raw password exists only in the request.
  *Why `UserCredentials` instead of the entity:* `auth` needs the hash, but the entity must not leave the `user` feature.
- **Response DTOs:** `UserResponse { id, email, fullName, role }` (token responses, `/me`);
  `UserDetailsResponse { id, email, fullName, role, enabled, createdAt, updatedAt }` and
  `UserPageResponse { items, page, size, totalElements, totalPages }` (employee management).
- **Endpoints:**
  | Method | Path | Auth | Request | Response |
  |---|---|---|---|---|
  | `GET` | `/api/users/me` | any token | — | `200` `UserResponse`; no/invalid token → `401` |
  | `POST` | `/api/employees` | `ADMIN` | `EmployeeCreateRequest { email, password (8–72), fullName }` | `201` `UserDetailsResponse` (role `EMPLOYEE`); e-mail taken → `409`; invalid → `400` |
  | `GET` | `/api/employees` | `ADMIN` | `q` (part of e-mail or name, case-insensitive), `enabled`, `page` (0), `size` (1–100, default 20) | `200` `UserPageResponse`, newest first |
  | `GET` | `/api/employees/{id}` | `ADMIN` | — | `200` `UserDetailsResponse`; not an employee → `404` |
  | `PUT` | `/api/employees/{id}` | `ADMIN` | `EmployeeUpdateRequest { email, fullName, enabled, password? }` (`password` omitted = unchanged) | `200` `UserDetailsResponse`; e-mail taken → `409` |
  | `DELETE` | `/api/employees/{id}` | `ADMIN` | — | `204`; the account is **deactivated**, not removed |
  Without a token → `401`; a citizen or employee → `403` (`SecurityConfig`: `/api/employees/**` `hasRole("ADMIN")`).
- **Employee management — how:** `EmployeeController` → `EmployeeService` (`EmployeeServiceImpl`) → `UserService` (all
  writes) + `TokenService.revokeAllForUser` + `PasswordEncoder`. Only rows with role `EMPLOYEE` are visible (the admin and
  citizens → `404`), so the admin cannot be edited or deactivated through these endpoints.
  - Password: 8–72 characters (Bean Validation) **and** ≤ 72 UTF-8 bytes (`common/util/Passwords.fitsBcrypt`, shared with
    `auth`), BCrypt-hashed before `UserService`.
  - A new password or `enabled = false` **revokes all refresh tokens** of the employee (the access token still works until
    it expires, ≤ 15 min).
  - `DELETE` = `enabled = false` + all refresh tokens revoked; idempotent. *Why not a real delete:* other rows point to
    the employee (`fake_discounts.reviewed_by`: who reviewed which case); deleting would break that history. An account
    is re-activated with `PUT … "enabled": true`.
  *Why a separate `EmployeeService` (not methods on `UserService`):* it needs `auth`'s `TokenService`, and
  `TokenServiceImpl` already depends on `UserService` — putting it into `UserServiceImpl` would create a circular bean
  dependency.
- **Super admin (bootstrap):** `user/config/AdminBootstrapRunner` (`ApplicationRunner`) on start:
  an `ADMIN` already exists → nothing (only **one** super admin; `ADMIN_*` is ignored and the password is **not** reset);
  `ADMIN_EMAIL` / `ADMIN_PASSWORD` empty → warning, nothing; password shorter than 8 characters or over 72 bytes →
  startup **fails** (misconfiguration must be visible); e-mail used by another account → warning, nothing; otherwise the
  admin is created (`ADMIN_FULL_NAME`, default "Super admin"). After the first start the env variables can be removed.
  *Why from configuration:* there is nobody to create the first admin through the API.
  It replaces the earlier `EmployeeBootstrapRunner` (`EMPLOYEE_*`), removed on 2026-12-02 — employees are created by the
  admin now.
- **Tests:** `EmployeeServiceImplTest` (create + hash, `409`, 72-byte limit, only employees visible, password change and
  deactivation revoke sessions), `AdminBootstrapRunnerTest` (one admin only, not configured, e-mail taken, short password).
  Verified against PostgreSQL: admin bootstrap, `401`/`403`, create / duplicate `409` / validation `400` / list / get /
  admin via `/employees` `404` / update e-mail + password (old password `401`) / delete → login `401`, refresh tokens
  revoked.

### auth
- **Package:** `main.example.hisba_main.auth` · **Tables:** `pending_registrations`, `refresh_tokens` · **Base path:** `/api/auth`
- **Purpose:** citizen registration with an e-mail (Gmail) code, login for all roles (`CITIZEN`, `EMPLOYEE`, `ADMIN`), JWT access tokens and
  rotating refresh tokens.
- **Endpoints** (all public; a `Bearer` header sent to `/api/auth/**` is ignored):
  | Method | Path | Request | Response |
  |---|---|---|---|
  | `POST` | `/api/auth/register` | `RegisterRequest { email, password, fullName }` | `202` `RegistrationResponse { email, codeExpiresAt, resendAvailableAt }`; non-allowed domain / invalid body → `400`; e-mail registered → `409`; repeated within cooldown → `429` |
  | `POST` | `/api/auth/register/resend` | `ResendCodeRequest { email }` | `202` `RegistrationResponse`; no pending registration → `404`; within cooldown → `429` |
  | `POST` | `/api/auth/register/verify` | `VerifyRegistrationRequest { email, code }` | `201` `AuthTokenResponse` (account created and logged in); wrong / expired code or too many attempts → `400`; e-mail taken meanwhile → `409` |
  | `POST` | `/api/auth/login` | `LoginRequest { email, password }` | `200` `AuthTokenResponse`; wrong e-mail/password or disabled user → `401` (same message for all) |
  | `POST` | `/api/auth/refresh` | `RefreshTokenRequest { refreshToken }` | `200` `AuthTokenResponse` (new access **and** new refresh token); invalid/expired/revoked → `401` |
  | `POST` | `/api/auth/logout` | `RefreshTokenRequest { refreshToken }` | `204` (idempotent, unknown token is ignored) |
  `AuthTokenResponse { tokenType: "Bearer", accessToken, accessTokenExpiresAt, refreshToken, refreshTokenExpiresAt, user }`.
- **Registration — how:** `AuthController` → `RegistrationService` (`RegistrationServiceImpl`):
  1. `register`: e-mail normalized; domain must be in `REGISTRATION_ALLOWED_EMAIL_DOMAINS` (default `gmail.com`; empty =
     any); password 8–72 characters **and** ≤ 72 UTF-8 bytes (BCrypt limit, `common/util/Passwords`); `UserService.existsByEmail` → `409`;
     an older pending row of the same e-mail is replaced (only after the resend cooldown). A 6-digit code
     (`SecureRandom`) is generated; password **and** code are stored BCrypt-hashed in `pending_registrations`; the code
     is sent by `VerificationCodeSender`. The row is saved first and the e-mail sent inside the same transaction, so a
     mail failure rolls the row back (`503`).
  2. `verify`: code must be unexpired (`REGISTRATION_CODE_TTL`, 10 min) and attempts `< REGISTRATION_MAX_ATTEMPTS` (5);
     a wrong code increments `attempts` (the transaction uses `noRollbackFor = BadRequestException` so the counter is
     committed). Right code → `UserService.create(…, CITIZEN)` with the stored hash → pending row deleted →
     `TokenService.issue` (the citizen is logged in right away).
  3. `resend`: new code, `attempts = 0`, allowed once per `REGISTRATION_RESEND_COOLDOWN` (60 s).
  *Why a separate `pending_registrations` table (not `users.enabled = false`):* unconfirmed e-mails never become
  accounts, `users.email` stays unique for real people only, and an abandoned registration does not block the e-mail
  (it is simply replaced). *Why hash the code:* a database leak must not reveal valid codes. *Why attempts + TTL:* a
  6-digit code can be brute-forced without them.
  *Not done yet:* expired pending rows are not cleaned up automatically (they are replaced on the next registration).
- **E-mail sending (`VerificationCodeSender`):**
  - `MailVerificationCodeSender` (`MAIL_ENABLED=true`) — Spring `JavaMailSender`, Gmail SMTP by default
    (`MAIL_HOST=smtp.gmail.com`, `MAIL_PORT=587`, STARTTLS, `MAIL_USERNAME`, `MAIL_PASSWORD` = a Google **App Password**,
    `MAIL_FROM` defaults to `MAIL_USERNAME`). Text is in Uzbek.
  - `LoggingVerificationCodeSender` (`MAIL_ENABLED=false`, the default) — writes the code to the log at `WARN` instead of
    sending. *Why:* local development and tests work without SMTP credentials. **Production must set `MAIL_ENABLED=true`.**
- **Login — how:** `AuthService.login` → `UserService.findCredentialsByEmail` → enabled + `PasswordEncoder.matches` →
  `TokenService.issue`. Same `401` message for unknown e-mail, wrong password and disabled user.
  *Note:* there is no login rate limit / lockout yet.
- **Tokens (`TokenService` / `TokenServiceImpl`):**
  - **Access token:** JWT, HS256, signed with `JWT_SECRET` (≥ 32 bytes, checked at start), TTL `JWT_ACCESS_TOKEN_TTL`
    (15 min). Claims: `iss` (`JWT_ISSUER`, `hisba-main`), `sub` = user id, `iat`, `exp`, `email`, `role`
    (`CITIZEN`/`EMPLOYEE`). Not stored on the server.
  - **Refresh token:** 32 random bytes (Base64URL), **not** a JWT; only its SHA-256 hash is stored in `refresh_tokens`
    (`user_id` FK → `users`, `token_hash` unique, `expires_at`, `revoked_at`), TTL `JWT_REFRESH_TOKEN_TTL` (30 days).
  - **Rotation:** every `/refresh` revokes the used token and issues a new pair. If a **revoked** token is used again,
    all refresh tokens of that user are revoked (stolen-token detection) → `401`.
  - **Logout:** revokes the given refresh token; the access token simply expires (≤ 15 min).
  - **`revokeAllForUser(userId)`:** revokes every refresh token of a user; used when an employee is deactivated or gets a
    new password (`EmployeeService`).
  *Why HS256 with one secret:* only this service issues and verifies tokens; RSA keys and a JWKS endpoint are needed
  only when another service must verify tokens itself. *Why short access + server-side refresh:* access tokens are
  checked without a DB query, while logout / blocking still takes effect within 15 minutes.
  *Why refresh tokens are hashed:* a database leak must not give working sessions.
- **Security configuration (`auth/config/SecurityConfig`, `JwtConfig`, `AuthProperties`):**
  - Spring Security, stateless (no session, no CSRF, no form/basic login); OAuth2 Resource Server validates the
    `Authorization: Bearer` JWT (signature, `exp`, `iss`); the `role` claim becomes the authority `ROLE_<role>`.
  - Access rules: `/api/auth/**` public; `/api/users/**` authenticated; `/api/employees/**` role `ADMIN`;
    `/api/fake-discounts/**` roles `EMPLOYEE` and `ADMIN` (the super admin can see everything an employee sees)
    (`401` without a token, `403` for a wrong role); **everything else is still public**
    (sites, products, dashboards, Swagger) so the frontend and hisba-ai keep working. A request to those public
    endpoints **with** an invalid/expired Bearer token gets `401` (the frontend must not send stale tokens).
  - `BearerTokenResolver` ignores the header on `/api/auth/**`, so an expired access token never blocks login/refresh.
  - CORS: `http.cors()` uses the existing `CorsConfig` (`WebMvcConfigurer`) — preflight verified.
  - `PasswordEncoder` = `PasswordEncoderFactories.createDelegatingPasswordEncoder()` (BCrypt, `{bcrypt}` prefix allows
    changing the algorithm later without breaking stored hashes).
  - Swagger: security scheme `bearerAuth` (`OpenApiConfig.BEARER_AUTH`) — "Authorize" button in Swagger UI.
- **Permissions (later):** roles are already in the token; adding permissions = a `permissions` claim (or a
  role → permission table) + `@PreAuthorize` / `requestMatchers(...).hasRole(...)`. No such rules exist yet.
- **Settings:**
  | Env | Default | Purpose |
  |---|---|---|
  | `JWT_SECRET` | dev-only value in `application.yaml` | HS256 key, ≥ 32 bytes; **must be set in production** |
  | `JWT_ISSUER` | `hisba-main` | `iss` claim |
  | `JWT_ACCESS_TOKEN_TTL` / `JWT_REFRESH_TOKEN_TTL` | `15m` / `30d` | token lifetimes |
  | `REGISTRATION_ALLOWED_EMAIL_DOMAINS` | `gmail.com` | comma-separated; empty = any domain |
  | `REGISTRATION_CODE_TTL` / `REGISTRATION_RESEND_COOLDOWN` / `REGISTRATION_MAX_ATTEMPTS` | `10m` / `60s` / `5` | code rules |
  | `MAIL_ENABLED` | `false` | `true` = send by SMTP, `false` = log the code |
  | `MAIL_HOST` / `MAIL_PORT` / `MAIL_USERNAME` / `MAIL_PASSWORD` / `MAIL_FROM` | `smtp.gmail.com` / `587` / — / — / `MAIL_USERNAME` | SMTP |
  | `ADMIN_EMAIL` / `ADMIN_PASSWORD` / `ADMIN_FULL_NAME` | empty / empty / "Super admin" | the one super admin, created on start if no `ADMIN` exists (see `user`) |
- **Tests:** `RegistrationServiceImplTest` (hashing, domain, 409, 72-byte limit, cooldown, wrong/expired code,
  attempts, success), `TokenServiceImplTest` (JWT claims, hashed refresh token, rotation, reuse → revoke all,
  expired/unknown/disabled), `AuthServiceImplTest`. The whole flow was also run against PostgreSQL with curl
  (register → verify → me → login → refresh → reuse → logout, employee login, CORS preflight).
- **Validation messages:** `spring.web.locale: en` + `locale-resolver: fixed`, so Bean Validation messages are always
  English (otherwise they follow the server's JVM locale, e.g. Russian).

### Error handling (`common/exception/`)
- **What:** `NotFoundException` → `404`, `BadRequestException` → `400`, `ConflictException` → `409`,
  `UnauthorizedException` → `401`, `TooManyRequestsException` → `429`, `ServiceUnavailableException` (e.g. Kafka down) → `503`, `MailException` → `503`,
  `MethodArgumentNotValidException` (`@Valid` body) → `400` with `field: message; …`, `MethodArgumentTypeMismatchException`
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

### Server port (`application.yaml` → `server.port`)
- **What:** the application listens on port `8089` (env `SERVER_PORT`, default `8089`); the `Dockerfile` exposes `8089`.
- **Why not the default `8080`:** `8080` is commonly taken by other local services; a fixed project port lets the
  frontend and hisba-ai use one known address (`http://localhost:8089`). Env-configurable so another environment can
  change it without a rebuild.

### Database configuration (`application.yaml` → `spring.datasource`, `spring.jpa`)
- **What:** PostgreSQL connection and JPA/Hibernate settings.
- **How:** every value comes from an environment variable with a local-dev default:
  | Env | Default | Purpose |
  |---|---|---|
  | `DB_URL` | `jdbc:postgresql://localhost:5432/hisba` | JDBC URL |
  | `DB_USERNAME` / `DB_PASSWORD` | `postgres` / `postgres` | credentials |
  | `DB_POOL_MAX_SIZE` / `DB_POOL_MIN_IDLE` | `10` / `2` | HikariCP pool (`hisba-main-pool`) |
  | `JPA_DDL_AUTO` | `update` | Hibernate schema handling |
  | `JPA_SHOW_SQL` | `false` | log SQL statements |
| `DB_INIT_MODE` | `always` | run `db/extensions.sql` (`pg_trgm`), `db/fake-discounts.sql` (partial unique index) and `db/users.sql` (`users_role_check` with all `Role` values) on start, **after** Hibernate DDL (`spring.jpa.defer-datasource-initialization: true`); `never` if a DBA manages them |
- **Why env variables:** real passwords never live in git; each environment (dev, docker, prod) sets its own.
- **Why `ddl-auto: update` (for now):** there is no migration tool (Flyway/Liquibase) yet, so Hibernate creates
  tables, unique keys and CHECK constraints from the entities. Production must use `validate` (or `none`) once
  migrations are added — `update` never drops or fixes changed columns and is unsafe on real data.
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
| 2026-12-03 | Site page tabs: `GET /api/sites/{siteId}/promotions` (promotions running in the period, `ACTIVE`/`ENDED`, filters + sort + paging) and `GET /api/sites/{siteId}/brands/stats` (per brand: products, on sale, average discount, price changes, promotions started, out of stock); `PromotionResponse` gains `status` and `endedAt` | The marketplace page tabs "Aksiyalar" and "Brendlar" use the page period selector; promotions are found from sale start/end change rows only, which keeps the query ~300 ms on the largest site |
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
| 2026-12-02 | "Xabar yuborish": `POST /api/fake-discounts/{id}/warning` publishes `WarningPromotionMessage` (case + full promotion details + sender) to the new Kafka topic `warning-promotion` (created by a `NewTopic` bean, key = case id, JSON string value); synchronous send with `acks=all` + idempotence, `503` when Kafka is down | hisba-ai consumes the warnings; the message carries everything so the AI needs no extra API call; the employee only gets success when the broker stored the message |
| 2026-12-02 | Role `ADMIN`: one super admin created on start from `ADMIN_*` env (only if no admin exists); employee CRUD `/api/employees` for `ADMIN` only (create, list/search, get, update incl. password, `DELETE` = deactivate + revoke refresh tokens); `/api/fake-discounts` open to `ADMIN` too; `EmployeeBootstrapRunner` / `EMPLOYEE_*` removed; `PasswordPolicy` moved to `common/util/Passwords`; `TokenService.revokeAllForUser`; `db/users.sql` re-creates `users_role_check` | Owner: a super admin creates Competition Committee employees; deactivation instead of deletion keeps the review history (`fake_discounts.reviewed_by`); Hibernate does not update enum CHECK constraints, so the first `ADMIN` insert would have failed |
| 2026-12-02 | `fake_discounts` reworked into **cases**: one row per violation (both rules in one row as flags), at most one open (`NEW`) case per product — repeats update it (`detections_count`) — guarded by a partial unique index; status `NEW → REVIEWED` with `reviewed_at` / `reviewed_by` / `review_note`; employee-only API `GET /api/fake-discounts`, `GET /{id}`, `POST /{id}/review`; old table dropped and rebuilt by the backfill | Owner: one illegal case must never be stored two or three times; an employee notifies the seller and marks the case reviewed themselves; only Competition Committee employees may see these cases |
| 2026-12-02 | Daily fake discount cron `FakeDiscountScanJob` (`@Scheduled`, every 15 min 04:00–11:45 Tashkent): runs `scanAll()` once a day after hisba-crawler's 03:00 crawl has arrived and no price data came for 30 min; `@EnableScheduling` in `common/config/SchedulingConfig`; index `idx_price_history_created_at` | Owner asked for a daily check after the crawler; the crawler's end time varies and it sends no "finished" event, so the job waits for today's data and a quiet period instead of a fixed time |
| 2026-12-02 | Fake discount detection: new `fakediscount` feature, table `fake_discounts` (product, site, promotion start row, type, evidence); rules `PRICE_RAISED_BEFORE_DISCOUNT` and `INFLATED_OLD_PRICE` against the 30-day in-stock window before the promotion start; checked in ingestion for every new price row and backfilled on startup (idempotent) | Owner asked to find artificial "raise then discount" and store product + site; the 30-day lowest-price reference is the common legal standard; evaluating only promotion starts keeps results stable and cheap |
| 2026-12-02 | Promotions API: `GET /api/promotions` (active promotions, filters + sort + paging) and `GET /api/promotions/{id}` (details for hisba-ai: run, prices before it, 120-day history); promotion = run of consecutive on-sale observations, id = its start row; `ProductService.findResponsesByIds` added | "Aksiyalar" page and the "Batafsil" AI request; no new table — promotions are derived from price history, and the start-row id stays stable while the promotion lasts |
| 2026-12-02 | Authentication: `user` feature (`users`, roles `CITIZEN`/`EMPLOYEE`) + `auth` feature (`pending_registrations`, `refresh_tokens`); citizens register with e-mail (Gmail only by default) + password + 6-digit e-mail code; employees cannot register (first one from `EMPLOYEE_*` env); JWT HS256 access token (15 min) + hashed rotating refresh token (30 days); existing API stays public, `/api/users/**` needs a token | Owner asked for Gmail + password registration and JWT; codes and refresh tokens are hashed so a DB leak gives no access; rotation detects stolen refresh tokens; permissions will be added on top of the role claim |
| 2026-12-02 | Overview adds `promotionRanking` (all sites ranked by products on sale now, then average discount); `ProductPriceHistoryService.getPromotionsBySite` groups the latest price row per product by `site_id`, names via `SiteService` | "Top aksiya qilayotgan saytlar" card in the same request; SQL stays inside price-history data, site data through its own service |
| 2026-12-02 | Server port `8089` (`server.port: ${SERVER_PORT:8089}`, Dockerfile `EXPOSE 8089`) | Fixed known address for frontend and hisba-ai; avoids the often-busy `8080` |
| 2026-12-02 | Main dashboard cards: `GET /api/sites/overview` → `SitesOverviewResponse { products, sites, brands, priceChanges }` (all marketplaces, price changes in the last 24 hours); `countAll()` in `SiteService`/`ProductService`/`BrandService`, `ProductPriceHistoryService.countAllPriceChanges`; index `idx_price_history_scraped_at` | One request for the four top cards; each number comes from its owning service; the index keeps the all-sites period scan cheap |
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
