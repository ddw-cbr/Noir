# Задачи: настройка на Google Tasks и Microsoft To Do

Noir чете и променя задачите чрез официалните API на Google и Microsoft. И двете изискват
приложението да е регистрирано при тях веднъж. Данните за вход остават само на телефона.

## Google Tasks (около 10 минути)

1. Отворете https://console.cloud.google.com и създайте нов проект, напр. **Noir**.
2. **APIs & Services → Library** → потърсете **Google Tasks API** → **Enable**.
3. **Google Auth Platform** (OAuth consent screen) → **Get started**:
   - App name: `Noir`, support email: вашият имейл → **External** → контактен имейл → **Create**.
   - **Audience**: под *Test users* добавете своя Gmail. По желание натиснете **Publish app**
     (статус *In production*), иначе Google иска ново влизане на всеки 7 дни.
     Ще видите предупреждение „Google hasn't verified this app“ → **Advanced → Go to Noir**.
4. **Clients → Create client → Android**:
   - Package name: `app.noir.launcher`
   - SHA-1: `F3:FD:51:7C:00:DE:13:49:0A:D5:B7:DA:CE:89:4D:44:F5:CD:7D:DF`
   - **Create**. Нищо не трябва да се копира в Noir.
5. В Noir: добавете уиджет **Google Tasks** и го докоснете → изберете акаунта → разрешете достъпа.

## Microsoft To Do (около 10 минути)

1. Отворете https://entra.microsoft.com (или https://portal.azure.com → *App registrations*)
   и влезте с акаунта, в който е To Do.
2. **App registrations → New registration**:
   - Name: `Noir`
   - Supported account types: **Personal Microsoft accounts only**
   - Redirect URI: платформа **Public client/native (mobile & desktop)**, адрес `app.noir.launcher://auth`
   - **Register**.
3. Копирайте **Application (client) ID**.
4. **Authentication** → *Allow public client flows* → **Yes** → **Save**.
5. В Noir: Настройки → Задачи → **Microsoft Client ID** → поставете го.
6. Добавете уиджет **Microsoft To Do** и го докоснете → влезте в браузъра → разрешете достъпа.

## Използване

- Двата уиджета автоматично стават един стак: плъзнете настрани, за да минете от Tasks към To Do.
- Докоснете задача, за да я отметнете. Повтарящите се (↻) в To Do създават следващата сами.
- „+ Добави“ създава задача в показания списък. Докоснете името на списъка за следващия списък.
