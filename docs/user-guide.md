# User guide — KDVC

KDVC (Keep Daily Virtual Check-in) simplifies attendance for in-person classes at UFCG. Teachers start a class with one tap and see who arrives; students register presence from their phone when close to the classroom.

## Getting access

- Sign in with your **institutional Google account**.
- `@computacao.ufcg.edu.br` or `@dsc.ufcg.edu.br` → you enter as **teacher**.
- `@ccc.ufcg.edu.br` → you enter as **student**.
- Any other e-mail is rejected.

If it's your first student login, the app asks for your **matrícula** (student ID) — it's required to register presence and appears on the teacher's lists and CSV exports.

## Student

### Home

Your home screen has one job: getting your presence in. When a teacher starts a class nearby, a big **"Aula acontecendo agora"** card appears at the top with a **"Marcar presença"** button. Tap it and the card turns green with **"Presença registrada"**.

- While nothing is nearby you'll see **"Procurando aula por perto…"**.
- If your phone can't find the class (Bluetooth off, old phone, too far away), tap **"Digitar código"** and type the **6 numbers** shown on the teacher's screen. The code changes every 30 seconds, so it has to be typed in class.
- Below that are your disciplines. Tap one to see your attendance percentage and which classes you attended.

### Join a discipline

Tap **"Entrar em turma"** (bottom right) and type the **7-character code** from your teacher. The discipline appears in your list right away.

### Tips

- Detection only runs while the KDVC app is open on screen, which saves battery.
- Tap your avatar (top right) to edit your name, photo and matrícula, or to sign out.
- The first time, the app asks for Bluetooth access (on Android 8–11 this is shown as "location", and location must be turned on). Nothing about your location is collected.

## Teacher

### Home

Your home screen lists your disciplines with the number of students. Tap **"Nova disciplina"** to create one. While a class is running, a **"Chamada em andamento"** banner at the top takes you back to it.

### Discipline screen

- **"Iniciar chamada"**: type the topic (today's date is pre-filled) and tap **Começar**. The live attendance screen opens.
- **Aulas tab:** every class with its date and `present/total`. Tap a class to mark or unmark students. The **⋮** menu has **Reabrir chamada**, **Exportar CSV** and **Excluir**.
- **Alunos tab:** the 7-character **join code** (**Compartilhar** / **Gerar outro**), **Adicionar por e-mail** (paste a list or pick a file; missing `@ccc` accounts are created, and e-mails that aren't student e-mails are listed as ignored), and the student list. Each student account works on **one phone only**; when a student changes phones, tap ↻ next to their name (**Liberar troca de celular**) and they can sign in on the new one.
- **⋮ (top right):** export the full-course CSV (`matricula, nome, presencas, aulas, percentual`), edit or delete the discipline.

### Live attendance

- A big **present / total** counter that refreshes every ~5 seconds.
- The **6-digit code** with a ring showing when it changes (every 30 s). Show or say it to students whose phones can't detect the class.
- The Bluetooth status. If your phone can't broadcast, you'll see a message and students use the code instead.
- Tap any student to mark or unmark them by hand. Absent students are listed first.
- The class keeps broadcasting with the screen off. A notification shows the count and has an **Encerrar** button.
- **"Encerrar chamada"** closes attendance. The class stays in the history and can be reopened.

## Requirements

- Android 8.0 or newer. Bluetooth is optional: without it, use the 6-digit code.
- Internet connection (teachers need it to start classes, students to register presence).

## Privacy

- Presence is tied to your institutional account and matrícula.
- Photos you pick for your profile or a discipline are sent to the KDVC server and stored with your account.
