# Ticket04: approved search comparison correction

This is an addendum to the migration spec's behavior-preservation requirement, approved explicitly by the user on 2026-12-10. It is separate from ticket03's email correction.

The original `sp_Organize_Search` was reproduced in a new synthetic `ticket04_oracle` database inside the isolated restored MySQL8.4.13 container. Calling it with an existing owner and `Seed` raises1267/HY000: illegal mix of `utf8mb4_unicode_ci` and `utf8mb4_0900_ai_ci` for `like`. No live source routine was invoked.

The approved correction makes the PostgreSQL search compare title/content and keyword with the table's case/accent-insensitive comparison. Parameters, all note columns in original order, owner/deleted filters, `%`/`_`/backslash wildcard behavior, SQL NULL behavior and ordering stay unchanged. Search orders by pinned flag then updated time, without Home's pinned-time key. Stored strings are not normalized or trimmed.

A separate synthetic MySQL oracle procedure changes only the keyword parameter's collation to `utf8mb4_unicode_ci`; its results provide the expected search order and case/accent/wildcard/NULL behavior. This does not authorize correction of other source defects.
