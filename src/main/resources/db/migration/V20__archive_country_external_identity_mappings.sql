CREATE TABLE legacy_country_external_identities LIKE external_identities;

INSERT INTO legacy_country_external_identities
SELECT *
FROM external_identities
WHERE resource_type = 'COUNTRY';

DELETE FROM external_identities
WHERE resource_type = 'COUNTRY';
