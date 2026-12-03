# Cannon To Sable (NeoForge 1.21.1)

Патч-аддон для **Create Big Cannons** (NeoForge 1.21.1) + **Sable** (с опциональной поддержкой **CBC Neo Warfare**), который переводит собранные пушки с Create Contraption (`PitchOrientedContraptionEntity`) на физические **Sable SubLevel**.

## Возможности

1. **Все пушки — физические Sable SubLevel**:
   - **Big Cannons** (`createbigcannons`)
   - **Autocannons** (`createbigcannons`)
   - **Medium Cannons** (`cbcmodernwarfare` / CBC Neo Warfare, опционально)
   - Поддерживаются лафеты: `CannonMountBlockEntity`, `FixedCannonMountBlockEntity` и `CompactCannonMountBlockEntity` (из CBC Neo Warfare).
   - Пушка удерживается на оси лафета через `GenericConstraintHandle` (6 степеней свободы, отключены коллизии с корпусом/лафетом) и точно синхронизируется по yaw/pitch на каждом physics substep (работает как на статичной земле, так и на подвижных кораблях/танках Sable).
2. **Перезарядка Big Cannons без расфизичивания**:
   - Поскольку блоки Big Cannon остаются реальными блоками в мире (в плоте Sable SubLevel), работают:
     - **Ram Rod** и **Worm** (`useOn` напрямую по блокам SubLevel);
     - **Cannon Loader** / поршни Create;
     - **Quick-Firing Breech** (открытие/закрытие, выброс гильзы и дыма, ручная загрузка снарядов, загрузка Mechanical Arm);
     - **Sliding Breech** и **Screw Breech** (открытие/закрытие кинетикой Create прямо на SubLevel, прямая ручная загрузка снарядов в открытый ствол/казённик, защита от выстрела при открытом затворе);
     - **Drop Mortar** (заброс мин в собранный миномёт).
3. **Выбивание ствола другой пушки**:
   - Так как собранная пушка — реальный Sable SubLevel, снаряды (`AbstractCannonProjectile`, в т.ч. Big Cannon, Autocannon и Medium Cannon) и взрывы проходят стандартный `Level.clip` по блокам SubLevel, пробивают броню и разрушают блоки ствола.
   - При попадании в ствол:
     - Разрушенные блоки удаляются прямо из SubLevel, а отсечённая передняя часть ствола отделяется Sable (`SubLevelHeatMapManager`) в падающий физический обломок.
     - Оставшийся укороченный ствол продолжает стрелять с учётом оставшейся длины (меньше скорость / выше разброс).
     - Если выбит опорный блок на цапфах (`plotAnchor`), лафет автоматически отпускает ограничение и пушка физически падает.
   - При собственном выстреле снаряд на 2 тика игнорирует SubLevel своей пушки (`ClipContextExtension.sable$setIgnoredSubLevel`), поэтому никогда не задевает собственный дульный срез.

## Зависимости (Minecraft 1.21.1, NeoForge)

- **NeoForge** `21.1.228+`
- **Create** `6.0.7 – 6.0.x`
- **Ritchie's Projectile Library** `2.1.2+`
- **Create Big Cannons** `5.11.6+`
- **Sable** `2.0.0+`
- **CBC Neo Warfare** (`cbcmodernwarfare`, опционально — для Medium Cannons и Compact Cannon Mount)

## Сборка

```bash
./gradlew build
```

Готовый JAR: `build/libs/cannontosable-1.0.0+mc.1.21.1-neoforge.jar`
