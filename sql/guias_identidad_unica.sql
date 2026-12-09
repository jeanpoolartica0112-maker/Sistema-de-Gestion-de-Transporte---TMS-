-- La consulta debe devolver cero filas antes de aplicar la restricción.
SELECT tipo_guia, serie, correlativa, COUNT(*) AS cantidad
FROM guias
WHERE serie IS NOT NULL AND correlativa IS NOT NULL
GROUP BY tipo_guia, serie, correlativa
HAVING COUNT(*) > 1;

ALTER TABLE guias
    ADD CONSTRAINT uk_guias_tipo_serie_correlativa UNIQUE (tipo_guia, serie, correlativa);
