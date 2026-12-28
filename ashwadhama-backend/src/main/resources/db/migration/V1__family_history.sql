create table app_users (
    id uuid primary key,
    full_name varchar(100) not null,
    email varchar(254) not null unique,
    password_hash varchar(100) not null,
    created_at timestamptz not null default now(),
    check (email = lower(trim(email)))
);

create table family_members (
    id uuid primary key,
    owner_id uuid not null references app_users(id) on delete cascade,
    name varchar(100) not null,
    relation varchar(64) not null,
    generation integer not null check (generation between 1 and 3),
    lineage varchar(16) not null check (lineage in ('PATERNAL','MATERNAL','SELF')),
    birth_date date,
    living boolean not null,
    notes varchar(2000),
    unique(owner_id, id)
);

-- Direction: parent -> child. Spouse and sibling pairs are canonicalized.
create table relationships (
    id uuid primary key,
    owner_id uuid not null,
    from_id uuid not null,
    to_id uuid not null,
    kind varchar(16) not null check (kind in ('PARENT','SPOUSE','SIBLING')),
    foreign key(owner_id,from_id) references family_members(owner_id,id) on delete cascade,
    foreign key(owner_id,to_id) references family_members(owner_id,id) on delete cascade,
    check (from_id <> to_id),
    check (kind='PARENT' or from_id < to_id),
    unique(owner_id,from_id,to_id)
);
create index relationships_by_target on relationships(owner_id,to_id);

create table medical_records (
    id uuid primary key,
    owner_id uuid not null,
    member_id uuid not null,
    condition_name varchar(120) not null,
    category varchar(30) not null check (category in ('CARDIOVASCULAR','METABOLIC','ENDOCRINE','NEUROLOGICAL','RESPIRATORY','ONCOLOGY','OTHER')),
    onset_age integer check (onset_age between 0 and 125),
    severity varchar(16) not null check (severity in ('MILD','MODERATE','SEVERE','UNKNOWN')),
    status varchar(16) not null check (status in ('ACTIVE','MANAGED','RESOLVED','UNKNOWN')),
    notes varchar(2000),
    foreign key(owner_id,member_id) references family_members(owner_id,id) on delete cascade
);
create unique index one_record_per_condition on medical_records(owner_id,member_id,lower(trim(condition_name)));
create index records_by_category on medical_records(owner_id,category);
