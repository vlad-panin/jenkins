# Jenkins Shared Library (`ci-tools`) — учебный проект

Этот репозиторий содержит учебный пример **Jenkins Shared Library** (папки `vars/` и `src/`) вместе с `Jenkinsfile`, который эту библиотеку использует.

## Конфигурация в Jenkins

Проект настроен на локальном Jenkins (`http://localhost:8080`):

- **Папка `Development`** (`Properties → Pipeline Libraries`):
  - **Name:** `ci-tools`
  - **Default version:** `master`
  - **Load implicitly:** выключен (библиотека подключается явно в `Jenkinsfile` через `@Library('ci-tools') _`)
  - **Library Path:** `./`
  - **SCM:** Git, репозиторий `https://github.com/vlad-panin/jenkins.git`
- **Pipeline job `Development/test`:**
  - **Definition:** `Pipeline script from SCM`
  - **Branch Specifier:** `*/master`
  - **Script Path:** `Jenkinsfile`

---

## Структура репозитория

```text
.
├── Jenkinsfile                          # Пайплайн в Scripted-стиле, использующий библиотеку ci-tools
├── README.md                            # Описание проекта и этапов реализации
├── src/
│   └── com/example/ci/
│       └── TestRunner.groovy            # Класс с основной логикой проверок и состоянием
└── vars/
    ├── sayHello.groovy                  # Простейший глобальный шаг (echo)
    ├── runTestStage.groovy              # Глобальный шаг, создающий отдельный stage
    └── runChecksStage.groovy            # DSL-обёртка над классом TestRunner из src/
```

---

## Пошаговое развитие проекта: что есть что и зачем

### Шаг 1. Простейшая библиотека в `vars/` и подключение через `@Library`

Первыми были созданы:
- `vars/sayHello.groovy` — минимальный шаг общей библиотеки;
- `Jenkinsfile` — сначала в Declarative-стиле (`pipeline { agent any ... }`).

**Зачем нужна папка `vars/`:**
Каждый `.groovy`-файл в `vars/` Jenkins автоматически регистрирует как **глобальный шаг (DSL-функцию)**, доступный в `Jenkinsfile` по имени файла. Метод `call(...)` внутри файла становится точкой входа при вызове `sayHello('Jenkins')`.

**Зачем в `Jenkinsfile` строка `@Library('ci-tools') _`:**
Так как в настройках папки `Development` опция `Load implicitly` выключена, Jenkins не загружает библиотеку автоматически. Аннотация `@Library('ci-tools')` загружает библиотеку, а символ `_` в Groovy используется как заглушка, когда нам не нужно сразу импортировать конкретный класс из `src/`, а достаточно подключить глобальные шаги из `vars/`.

---

### Шаг 2. Создание `stage` внутри библиотеки и переход на Scripted Pipeline

Далее была добавлена функция `vars/runTestStage.groovy`, которая сама создаёт `stage(stageName)` и выполняет внутри него команды (`echo` и `sh`).

**Почему `Jenkinsfile` переписали с Declarative на Scripted-стиль (`node { ... }`):**
- **В Declarative Pipeline** (`pipeline { stages { ... } }`) внутри блока `stages` нельзя вызывать произвольные функции — синтаксис требует явных директив `stage(...)`. Чтобы вызвать библиотечный `stage` из Declarative `Jenkinsfile`, его приходится оборачивать в `stage('...') { steps { script { runTestStage(...) } } }`, из-за чего получается **вложенный** stage.
- **В Scripted Pipeline** (`node { ... }`) это ограничение отсутствует: вызов `runTestStage('Test from Library')` создаёт полноценный **отдельный верхнеуровневый** `stage` напрямую.

---

### Шаг 3. Разделение DSL и логики: зачем нужна папка `src/`

Чтобы показать назначение `src/`, были добавлены:
- `src/com/example/ci/TestRunner.groovy` — Groovy-класс в пакете `com.example.ci`;
- `vars/runChecksStage.groovy` — шаг-обёртка, создающий `stage` и вызывающий `TestRunner`.

**Почему нельзя (или не стоит) складывать всё только в `vars/`:**
1. **Засорение глобального пространства имён.** Любой файл из `vars/` автоматически становится публичным шагом во всех `Jenkinsfile`. Внутренние утилиты, парсеры, клиенты API и модели данных при размещении в `vars/` превращаются в глобальные функции без изоляции.
2. **Пакеты и полноценное ООП.** Скрипты в `vars/` работают как глобальные синглтоны без иерархии пакетов. Классы в `src/` поддерживают пакеты (`package com.example.ci`), конструкторы, приватные поля, наследование и позволяют создавать сколько угодно независимых экземпляров со своим состоянием (`new TestRunner(this, targetName)`).
3. **Разделение ответственности и тестирование.** Рекомендуемый паттерн для Jenkins Shared Library:
   - `vars/` — тонкий публичный DSL-интерфейс (принимает параметры, открывает `stage`, передаёт контекст в `src/`);
   - `src/` — переиспользуемая бизнес-логика, которую удобно покрывать unit-тестами (Spock/JUnit) без подъёма всего Jenkins Pipeline DSL.

**Важные особенности классов в `src/` для Jenkins:**
- **Нет прямого доступа к шагам Jenkins:** внутри `src/` нельзя просто написать `echo` или `sh`. Контекст пайплайна (`this`) передаётся явно в конструктор или метод (в примере — поле `steps`), после чего шаги вызываются как `steps.echo(...)` и `steps.sh(...)`.
- **`implements Serializable`:** Jenkins CPS может приостанавливать выполнение пайплайна и сохранять состояние на диск (в том числе между шагами `sh`), поэтому объекты из `src/`, живущие в пайплайне, должны быть сериализуемыми.
- **Циклы без CPS-ловушек:** в `TestRunner.runChecks` используется обычный `for (String cmd : commands)` вместо `.each { ... }`, так как замыкания в классах `src/` могут вызывать проблемы при CPS-трансформации в Jenkins.

---

## Что делает итоговый `Jenkinsfile`

В текущей версии `Jenkinsfile` запускает на узле (`node`) три последовательных этапа:

1. `stage('Greet')` — вызывает `sayHello('Jenkins')` из `vars/sayHello.groovy`.
2. `runTestStage('Test from Library')` — библиотечный шаг из `vars/runTestStage.groovy`, который сам создаёт этап `Test from Library` и выполняет тестовую shell-команду.
3. `runChecksStage('ci-tools', [...])` — библиотечный шаг из `vars/runChecksStage.groovy`, который открывает этап `Checks: ci-tools`, создаёт `TestRunner(this, 'ci-tools')` из `src/` и прогоняет переданный список команд (`echo "Lint OK"`, `echo "Unit tests OK"`).
