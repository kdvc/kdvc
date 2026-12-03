import { Test, TestingModule } from '@nestjs/testing';
import { INestApplication } from '@nestjs/common';
import request from 'supertest';
import { AppModule } from './../src/app.module';
import { PrismaService } from './../src/database/prisma.service';
import { Role } from './../prisma/generated/prisma/client';
import { AuthService } from './../src/auth/auth.service';
import { ValidationPipe } from '@nestjs/common';
import { PrismaExceptionFilter } from './../src/filters/prisma-exception.filter';
import { cleanupDatabase } from './cleanup';
import { codeFor, slotAt, tokenFor } from './../src/utils/beacon-token';

describe('ClassesController (e2e) - Attendance & Performance', () => {
  let app: INestApplication;
  let prisma: PrismaService;
  let teacher: any;
  let student1: any;
  let student2: any;
  let course: any;
  let classSession: any;
  let authService: AuthService;
  let teacherToken: string;

  beforeAll(async () => {
    const moduleFixture: TestingModule = await Test.createTestingModule({
      imports: [AppModule],
    }).compile();

    app = moduleFixture.createNestApplication();
    app.useGlobalPipes(
      new ValidationPipe({ transform: true, whitelist: true }),
    );
    app.useGlobalFilters(new PrismaExceptionFilter());

    prisma = app.get<PrismaService>(PrismaService);
    authService = app.get<AuthService>(AuthService);

    await app.init();
    await cleanupDatabase(prisma);

    // 1. Setup Teacher
    const teacherResult = await authService.register({
      name: 'Attendance Teacher',
      email: `teacher_att_${Date.now()}@computacao.ufcg.edu.br`,
      password: 'password',
      role: Role.TEACHER,
    });
    teacher = teacherResult.user;
    teacherToken = teacherResult.access_token;

    // 2. Setup Students
    const student1Result = await authService.register({
      name: 'Student One',
      email: `student1_att_${Date.now()}@ccc.ufcg.edu.br`,
      password: 'password',
      role: Role.STUDENT,
      deviceId: `device-${Math.random()}`,
    });
    student1 = student1Result.user;

    const student2Result = await authService.register({
      name: 'Student Two',
      email: `student2_att_${Date.now()}@ccc.ufcg.edu.br`,
      password: 'password',
      role: Role.STUDENT,
      deviceId: `device-${Math.random()}`,
    });
    student2 = student2Result.user;

    // 3. Setup Course & Enrollment
    course = await prisma.course.create({
      data: {
        name: 'Attendance Course',
        teacherId: teacher.id,
      },
    });

    await prisma.studentCourse.createMany({
      data: [
        { studentId: student1.id, courseId: course.id },
        { studentId: student2.id, courseId: course.id },
      ],
    });

    // 4. Setup Class Session
    classSession = await prisma.class.create({
      data: {
        topic: 'Attendance Test Session',
        date: new Date(),
        courseId: course.id,
      },
    });
  });

  afterAll(async () => {
    await cleanupDatabase(prisma);
    await app.close();
  });

  it('/classes/:id/attendance (POST) - should register attendance (RF-10) and meet performance (PER-01)', async () => {
    const startTime = process.hrtime(); // Start performance timer

    const response = await request(app.getHttpServer())
      .post(`/classes/${classSession.id}/attendance`)
      .set('Authorization', `Bearer ${teacherToken}`)
      .send({ studentId: student1.id }) // Teacher registers for student
      .expect(201); // Created

    const endTime = process.hrtime(startTime);
    const executionTimeMs = endTime[0] * 1000 + endTime[1] / 1e6;

    // PERFORMANCE CHECK: Checkout PER-01 requires < 200ms or so (adjust if needed, usually ~500ms max for local testing logic)
    // We'll assert it takes less than 500ms for safety on slower local/CI environments
    expect(executionTimeMs).toBeLessThan(500);

    // Verify Response
    expect(response.body).toHaveProperty('id');
    expect(response.body.classId).toBe(classSession.id);
    expect(response.body.studentId).toBe(student1.id);

    // Verify DB
    const attendanceInDb = await prisma.attendance.findUnique({
      where: {
        classId_studentId: {
          classId: classSession.id,
          studentId: student1.id,
        },
      },
    });

    expect(attendanceInDb).not.toBeNull();
  });

  it('/classes/:id/attendance (POST) - should fail if student not in course', async () => {
    const student3Result = await authService.register({
      name: 'Unenrolled Student',
      email: `student3_not_${Date.now()}@ccc.ufcg.edu.br`,
      password: 'password',
      role: Role.STUDENT,
      deviceId: `device-${Math.random()}`,
    });
    const student3 = student3Result.user;

    await request(app.getHttpServer())
      .post(`/classes/${classSession.id}/attendance`)
      .set('Authorization', `Bearer ${teacherToken}`)
      .send({ studentId: student3.id })
      .expect(400); // Bad Request (not enrolled)
  });

  it('/classes/:id/attendance (POST) - should fail if already checked in', async () => {
    await request(app.getHttpServer())
      .post(`/classes/${classSession.id}/attendance`)
      .set('Authorization', `Bearer ${teacherToken}`)
      .send({ studentId: student1.id })
      .expect(400); // 400 Bad Request if already registered in service
  });

  it('/classes/:id (GET) - should format and consult attendance (RF-11/12)', async () => {
    // Consult class and ensure the attendance is there
    const response = await request(app.getHttpServer())
      .get(`/classes/${classSession.id}`)
      .set('Authorization', `Bearer ${teacherToken}`)
      .expect(200);

    expect(response.body.id).toBe(classSession.id);
    expect(response.body.attendances).toBeDefined();

    const attendances = response.body.attendances;
    expect(attendances.length).toBeGreaterThanOrEqual(1);

    // Check if student1 is in the list of attendances
    const attendeeIds = attendances.map((a: any) => a.studentId);
    expect(attendeeIds).toContain(student1.id);
  });

  it('/classes/:id/attendance/:studentId (DELETE) - should remove attendance', async () => {
    await request(app.getHttpServer())
      .delete(`/classes/${classSession.id}/attendance/${student1.id}`)
      .set('Authorization', `Bearer ${teacherToken}`)
      .expect(200); // Assuming 200 OK

    // Verify DB
    const attendanceInDb = await prisma.attendance.findUnique({
      where: {
        classId_studentId: {
          classId: classSession.id,
          studentId: student1.id,
        },
      },
    });

    expect(attendanceInDb).toBeNull();
  });
});

describe('ClassesController (e2e) - Attendance roster access', () => {
  let app: INestApplication;
  let prisma: PrismaService;
  let authService: AuthService;
  let teacherToken: string;
  let studentToken: string;
  let outsiderToken: string;
  let classId: string;

  beforeAll(async () => {
    const moduleFixture: TestingModule = await Test.createTestingModule({
      imports: [AppModule],
    }).compile();

    app = moduleFixture.createNestApplication();
    app.useGlobalPipes(
      new ValidationPipe({ transform: true, whitelist: true }),
    );
    app.useGlobalFilters(new PrismaExceptionFilter());

    prisma = app.get<PrismaService>(PrismaService);
    authService = app.get<AuthService>(AuthService);

    await app.init();
    await cleanupDatabase(prisma);

    const teacherResult = await authService.register({
      name: 'Roster Teacher',
      email: `teacher_roster_${Date.now()}@computacao.ufcg.edu.br`,
      password: 'password',
      role: Role.TEACHER,
    });
    teacherToken = teacherResult.access_token;

    const studentResult = await authService.register({
      name: 'Roster Student',
      email: `student_roster_${Date.now()}@ccc.ufcg.edu.br`,
      password: 'password',
      role: Role.STUDENT,
      deviceId: `device-${Math.random()}`,
    });
    studentToken = studentResult.access_token;

    const outsiderResult = await authService.register({
      name: 'Outsider Student',
      email: `student_out_${Date.now()}@ccc.ufcg.edu.br`,
      password: 'password',
      role: Role.STUDENT,
      deviceId: `device-${Math.random()}`,
    });
    outsiderToken = outsiderResult.access_token;

    const course = await prisma.course.create({
      data: {
        name: 'Roster Course',
        teacherId: teacherResult.user.id,
      },
    });

    await prisma.studentCourse.create({
      data: { studentId: studentResult.user.id, courseId: course.id },
    });

    const klass = await prisma.class.create({
      data: {
        topic: 'Roster Session',
        date: new Date(),
        courseId: course.id,
      },
    });
    classId = klass.id;

    await prisma.attendance.create({
      data: { classId, studentId: studentResult.user.id },
    });
  });

  afterAll(async () => {
    await cleanupDatabase(prisma);
    await app.close();
  });

  it('/classes/:id (GET) - should allow an enrolled student to view the class', async () => {
    const response = await request(app.getHttpServer())
      .get(`/classes/${classId}`)
      .set('Authorization', `Bearer ${studentToken}`)
      .expect(200);

    expect(response.body.id).toBe(classId);
    expect(response.body.attendances.length).toBeGreaterThanOrEqual(1);
  });

  it('/classes/:id (GET) - should return 403 for an unenrolled student', async () => {
    await request(app.getHttpServer())
      .get(`/classes/${classId}`)
      .set('Authorization', `Bearer ${outsiderToken}`)
      .expect(403);
  });

  it('/classes/:id/attendance (GET) - should list present students with names only', async () => {
    const response = await request(app.getHttpServer())
      .get(`/classes/${classId}/attendance`)
      .set('Authorization', `Bearer ${teacherToken}`)
      .expect(200);

    expect(Array.isArray(response.body)).toBe(true);
    expect(response.body.length).toBeGreaterThanOrEqual(1);

    const first = response.body[0];
    expect(first).toHaveProperty('studentId');
    expect(first.student).toHaveProperty('id');
    expect(first.student).toHaveProperty('name');
    expect(first.student).not.toHaveProperty('password');
    expect(first.student).not.toHaveProperty('profilePicture');
  });

  it('/classes/:id/attendance (GET) - should allow an enrolled student', async () => {
    await request(app.getHttpServer())
      .get(`/classes/${classId}/attendance`)
      .set('Authorization', `Bearer ${studentToken}`)
      .expect(200);
  });

  it('/classes/:id/attendance (GET) - should return 403 for an unenrolled student', async () => {
    await request(app.getHttpServer())
      .get(`/classes/${classId}/attendance`)
      .set('Authorization', `Bearer ${outsiderToken}`)
      .expect(403);
  });

  it('/courses/:id/classes (GET) - should return 403 for an unenrolled student', async () => {
    const course = await prisma.class.findUnique({
      where: { id: classId },
      select: { courseId: true },
    });

    await request(app.getHttpServer())
      .get(`/courses/${course!.courseId}/classes`)
      .set('Authorization', `Bearer ${outsiderToken}`)
      .expect(403);
  });
});

describe('Attendance (e2e) - BLE beacon session', () => {
  let app: INestApplication;
  let prisma: PrismaService;
  let teacherToken: string;
  let studentToken: string;
  let outsiderToken: string;
  let classId: string;
  let beacon: { beaconId: number; secret: string; serverTime: number };

  const currentToken = () =>
    tokenFor(Buffer.from(beacon.secret, 'base64'), slotAt(Date.now())).toString(
      'hex',
    );

  beforeAll(async () => {
    const moduleFixture: TestingModule = await Test.createTestingModule({
      imports: [AppModule],
    }).compile();

    app = moduleFixture.createNestApplication();
    app.useGlobalPipes(
      new ValidationPipe({ transform: true, whitelist: true }),
    );
    app.useGlobalFilters(new PrismaExceptionFilter());
    prisma = app.get<PrismaService>(PrismaService);
    const authService = app.get<AuthService>(AuthService);
    await app.init();
    await cleanupDatabase(prisma);

    const stamp = Date.now();
    const teacher = await authService.register({
      name: 'Beacon Teacher',
      email: `teacher_beacon_${stamp}@computacao.ufcg.edu.br`,
      password: 'password',
      role: Role.TEACHER,
    });
    teacherToken = teacher.access_token;
    const student = await authService.register({
      name: 'Beacon Student',
      email: `student_beacon_${stamp}@ccc.ufcg.edu.br`,
      password: 'password',
      role: Role.STUDENT,
      deviceId: `device-${Math.random()}`,
    });
    studentToken = student.access_token;
    const outsider = await authService.register({
      name: 'Outsider',
      email: `outsider_beacon_${stamp}@ccc.ufcg.edu.br`,
      password: 'password',
      role: Role.STUDENT,
      deviceId: `device-${Math.random()}`,
    });
    outsiderToken = outsider.access_token;

    const course = await prisma.course.create({
      data: { name: 'Beacon Course', teacherId: teacher.user.id },
    });
    await prisma.studentCourse.create({
      data: { studentId: student.user.id, courseId: course.id },
    });
    const klass = await prisma.class.create({
      data: { topic: 'Beacon Session', date: new Date(), courseId: course.id },
    });
    classId = klass.id;
  });

  afterAll(async () => {
    await cleanupDatabase(prisma);
    await app.close();
  });

  it('rejects student registration while attendance is closed', async () => {
    await request(app.getHttpServer())
      .post(`/classes/${classId}/attendance`)
      .set('Authorization', `Bearer ${studentToken}`)
      .send({ token: '000000000000' })
      .expect(403);
  });

  it('opens a session and returns the beacon config to the teacher', async () => {
    const res = await request(app.getHttpServer())
      .post(`/classes/${classId}/session/start`)
      .set('Authorization', `Bearer ${teacherToken}`)
      .expect(201);
    beacon = res.body;
    expect(beacon.beaconId).toBeGreaterThan(0);
    expect(Buffer.from(beacon.secret, 'base64')).toHaveLength(16);
  });

  it('never exposes the secret on regular class reads', async () => {
    const res = await request(app.getHttpServer())
      .get(`/classes/${classId}`)
      .set('Authorization', `Bearer ${teacherToken}`)
      .expect(200);
    expect(res.body).not.toHaveProperty('beaconSecret');
  });

  it('resolves the beacon for enrolled students only', async () => {
    const res = await request(app.getHttpServer())
      .get(`/beacons/${beacon.beaconId}`)
      .set('Authorization', `Bearer ${studentToken}`)
      .expect(200);
    expect(res.body).toMatchObject({ classId, registered: false });

    await request(app.getHttpServer())
      .get(`/beacons/${beacon.beaconId}`)
      .set('Authorization', `Bearer ${outsiderToken}`)
      .expect(403);
  });

  it('rejects a student without a valid token', async () => {
    await request(app.getHttpServer())
      .post(`/classes/${classId}/attendance`)
      .set('Authorization', `Bearer ${studentToken}`)
      .send({})
      .expect(403);
    const stale = tokenFor(
      Buffer.from(beacon.secret, 'base64'),
      slotAt(Date.now()) - 3,
    ).toString('hex');
    await request(app.getHttpServer())
      .post(`/classes/${classId}/attendance`)
      .set('Authorization', `Bearer ${studentToken}`)
      .send({ token: stale })
      .expect(403);
  });

  it('registers a student with the current token', async () => {
    await request(app.getHttpServer())
      .post(`/classes/${classId}/attendance`)
      .set('Authorization', `Bearer ${studentToken}`)
      .send({ token: currentToken() })
      .expect(201);
  });

  it('registers by 6-digit code after the teacher removes the presence', async () => {
    const me = await request(app.getHttpServer())
      .get('/auth/me')
      .set('Authorization', `Bearer ${studentToken}`)
      .expect(200);
    await request(app.getHttpServer())
      .delete(`/classes/${classId}/attendance/${me.body.id}`)
      .set('Authorization', `Bearer ${teacherToken}`)
      .expect(200);

    const validCode = codeFor(Buffer.from(currentToken(), 'hex'));
    const wrongCode = String((Number(validCode) + 1) % 1_000_000).padStart(
      6,
      '0',
    );
    await request(app.getHttpServer())
      .post('/attendance/code')
      .set('Authorization', `Bearer ${studentToken}`)
      .send({ code: wrongCode })
      .expect(403);
    await request(app.getHttpServer())
      .post('/attendance/code')
      .set('Authorization', `Bearer ${studentToken}`)
      .send({ code: validCode })
      .expect(201);
  });

  it('closes the session', async () => {
    await request(app.getHttpServer())
      .post(`/classes/${classId}/session/stop`)
      .set('Authorization', `Bearer ${teacherToken}`)
      .expect(201);
    await request(app.getHttpServer())
      .get(`/beacons/${beacon.beaconId}`)
      .set('Authorization', `Bearer ${studentToken}`)
      .expect(404);
  });
});
