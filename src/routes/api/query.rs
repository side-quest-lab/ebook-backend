#[laravel::query]
pub(super) struct Page {
    pub(super) limit: Option<i64>,
    pub(super) offset: Option<i64>,
}

impl Page {
    pub(super) fn bounds(self) -> (i64, i64) {
        (
            self.limit.unwrap_or(20).clamp(1, 100),
            self.offset.unwrap_or_default().max(0),
        )
    }
}

pub(super) fn query_text(value: Option<&str>) -> Option<&str> {
    value.map(str::trim).filter(|value| !value.is_empty())
}
