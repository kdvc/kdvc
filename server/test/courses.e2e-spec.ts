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

describe('CoursesController (e2e) - Create Course', () => {
  let app: INestApplication;
  let prisma: PrismaService;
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
  });

  afterAll(async () => {
    await cleanupDatabase(prisma);
    await app.close();
  });

  it('/courses (POST) - should create a course when user is a teacher', async () => {
    // 1. Register Teacher (properly hashes password)
    const teacherResult = await authService.register({
      name: 'Creation Teacher',
      email: `teacher_creation_${Date.now()}@computacao.ufcg.edu.br`,
      password: 'password',
      role: Role.TEACHER,
    });
    const teacher = teacherResult.user;
    teacherToken = teacherResult.access_token;

    const createCourseDto = {
      name: 'E2E Test Course',
      description: 'Course created from e2e test',
      teacherId: teacher.id,
      schedules: [{ dayOfWeek: 1, startTime: '10:00', endTime: '12:00' }],
    };

    // 2. Request creation acting as the teacher
    const response = await request(app.getHttpServer())
      .post('/courses')
      .set('Authorization', `Bearer ${teacherToken}`)
      .send(createCourseDto)
      .expect(201);

    expect(response.body).toHaveProperty('id');
    expect(response.body.name).toBe(createCourseDto.name);
    expect(response.body.teacherId).toBe(teacher.id);
    expect(response.body.schedules).toBeDefined();
    expect(response.body.schedules.length).toBe(1);

    // 3. Verify in DB
    const courseInDb = await prisma.course.findUnique({
      where: { id: response.body.id },
      include: { schedules: true },
    });

    expect(courseInDb).not.toBeNull();
    expect(courseInDb?.name).toBe(createCourseDto.name);
    expect(courseInDb?.schedules.length).toBe(1);
    expect(courseInDb?.schedules[0].dayOfWeek).toBe(1);
  });

  it('/courses (POST) - should return 400 for invalid data', async () => {
    const teacherResult = await authService.register({
      name: 'Invalid Data Teacher',
      email: `teacher_invalid_${Date.now()}@computacao.ufcg.edu.br`,
      password: 'password',
      role: Role.TEACHER,
    });
    const teacher = teacherResult.user;
    const token = teacherResult.access_token;

    // Missing required field 'name'
    const invalidDto = {
      description: 'Missing name',
      teacherId: teacher.id,
    };

    await request(app.getHttpServer())
      .post('/courses')
      .set('Authorization', `Bearer ${token}`)
      .send(invalidDto)
      .expect(400); // Bad Request from class-validator
  });
});

describe('CoursesController (e2e) - Join code', () => {
  let app: INestApplication;
  let prisma: PrismaService;
  let authService: AuthService;
  let teacherToken: string;
  let studentToken: string;
  let studentId: string;
  let courseId: string;
  let joinCode: string;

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
      name: 'Join Teacher',
      email: `teacher_join_${Date.now()}@computacao.ufcg.edu.br`,
      password: 'password',
      role: Role.TEACHER,
    });
    teacherToken = teacherResult.access_token;

    const studentResult = await authService.register({
      name: 'Join Student',
      email: `student_join_${Date.now()}@ccc.ufcg.edu.br`,
      password: 'password',
      role: Role.STUDENT,
      deviceId: `device-${Math.random()}`,
    });
    studentToken = studentResult.access_token;
    studentId = studentResult.user.id;

    const createResponse = await request(app.getHttpServer())
      .post('/courses')
      .set('Authorization', `Bearer ${teacherToken}`)
      .send({ name: 'Join Code Course' })
      .expect(201);

    courseId = createResponse.body.id;
    joinCode = createResponse.body.joinCode;
  });

  afterAll(async () => {
    await cleanupDatabase(prisma);
    await app.close();
  });

  it('assigns a 7-character join code on course creation', () => {
    expect(joinCode).toMatch(/^[A-Z2-9]{7}$/);
  });

  it('/courses/join (POST) - should enroll the student', async () => {
    const response = await request(app.getHttpServer())
      .post('/courses/join')
      .set('Authorization', `Bearer ${studentToken}`)
      .send({ code: joinCode.toLowerCase() })
      .expect(201);

    expect(response.body.id).toBe(courseId);

    const enrollment = await prisma.studentCourse.findUnique({
      where: {
        studentId_courseId: { studentId, courseId },
      },
    });
    expect(enrollment).not.toBeNull();
  });

  it('/courses/join (POST) - should return 400 when already enrolled', async () => {
    await request(app.getHttpServer())
      .post('/courses/join')
      .set('Authorization', `Bearer ${studentToken}`)
      .send({ code: joinCode })
      .expect(400);
  });

  it('/courses/join (POST) - should return 404 for an invalid code', async () => {
    await request(app.getHttpServer())
      .post('/courses/join')
      .set('Authorization', `Bearer ${studentToken}`)
      .send({ code: 'ZZZZZZZ' })
      .expect(404);
  });

  it('/courses/join (POST) - should return 403 for teachers', async () => {
    await request(app.getHttpServer())
      .post('/courses/join')
      .set('Authorization', `Bearer ${teacherToken}`)
      .send({ code: joinCode })
      .expect(403);
  });

  it('/courses/:id/join-code/rotate (POST) - should issue a new code', async () => {
    const response = await request(app.getHttpServer())
      .post(`/courses/${courseId}/join-code/rotate`)
      .set('Authorization', `Bearer ${teacherToken}`)
      .expect(201);

    const newCode = response.body.joinCode;
    expect(newCode).toMatch(/^[A-Z2-9]{7}$/);
    expect(newCode).not.toBe(joinCode);

    const courseInDb = await prisma.course.findUnique({
      where: { id: courseId },
    });
    expect(courseInDb?.joinCode).toBe(newCode);
    joinCode = newCode;
  });

  it('/courses/:id/join-code/rotate (POST) - should return 403 for other teachers', async () => {
    const otherTeacher = await authService.register({
      name: 'Other Teacher',
      email: `teacher_other_${Date.now()}@computacao.ufcg.edu.br`,
      password: 'password',
      role: Role.TEACHER,
    });

    await request(app.getHttpServer())
      .post(`/courses/${courseId}/join-code/rotate`)
      .set('Authorization', `Bearer ${otherTeacher.access_token}`)
      .expect(403);
  });
});
