--changeset seed:003-seed-frontend-categories

INSERT INTO mc.development_branches (id, code, name, description)
VALUES
    (5, 'SCIENCE', 'Наука', 'Научные статьи, эксперименты и расширение кругозора'),
    (6, 'COOKING', 'Кулинария', 'Новые рецепты, здоровое питание и кулинарные навыки'),
    (7, 'MUSIC', 'Музыка', 'Практика на инструменте, теория музыки и развитие слуха')
ON CONFLICT (code) DO NOTHING;

INSERT INTO mc.quests (id, branch_id, parent_quest_id, title, description, difficulty, base_xp)
VALUES
    (5, 2, NULL, 'Послушать подкаст на иностранном языке 15 минут', 'Практика аудирования и выписывание новых фраз', 2, 30),
    (6, 3, NULL, 'Написать и протестировать новую фичу в пет-проекте', 'Небольшой инкремент кода с проверкой тестами', 3, 45),
    (7, 4, NULL, 'Медитация и дыхательная практика 10 минут', 'Фокус внимания и восстановление ресурса', 1, 20),
    (8, 5, NULL, 'Прочитать научную статью и записать 3 вывода', 'Развитие научного мышления и кругозора', 2, 35),
    (9, 6, NULL, 'Приготовить новое полезное блюдо по рецепту', 'Освоение новой техники на кухне', 2, 30),
    (10, 7, NULL, 'Позаниматься музыкой 20 минут', 'Отработка гамм, ритма или нового произведения', 2, 35)
ON CONFLICT (id) DO NOTHING;

INSERT INTO mc.quest_stats (quest_id, stat_code, stat_name, stat_points_reward, xp_multiplier)
VALUES
    (5, 'INT', 'Интеллект и эрудиция', 2, 1.15),
    (6, 'INT', 'Интеллект и эрудиция', 3, 1.25),
    (7, 'WIL', 'Сила воли и дисциплина', 2, 1.10),
    (8, 'INT', 'Интеллект и эрудиция', 2, 1.20),
    (9, 'WIL', 'Сила воли и дисциплина', 1, 1.10),
    (9, 'STR', 'Сила и выносливость', 1, 1.00),
    (10, 'INT', 'Интеллект и эрудиция', 1, 1.10),
    (10, 'WIL', 'Сила воли и дисциплина', 2, 1.15)
ON CONFLICT (quest_id, stat_code) DO NOTHING;

SELECT setval(pg_get_serial_sequence('mc.development_branches', 'id'), (SELECT MAX(id) FROM mc.development_branches));
SELECT setval(pg_get_serial_sequence('mc.quests', 'id'), (SELECT MAX(id) FROM mc.quests));
SELECT setval(pg_get_serial_sequence('mc.quest_stats', 'id'), (SELECT MAX(id) FROM mc.quest_stats));
