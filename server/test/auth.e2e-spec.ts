import { Test, TestingModule } from '@nestjs/testing';
import { INestApplication } from '@nestjs/common';
import type { Application } from 'express';
import request from 'supertest';
import { AppModule } from './../src/app.module';
import { PrismaService } from './../src/database/prisma.service';
import { AuthService } from './../src/auth/auth.service';
import { Role } from './../prisma/generated/prisma/client';
import { ValidationPipe } from '@nestjs/common';
import { PrismaExceptionFilter } from './../src/filters/prisma-exception.filter';
import { cleanupDatabase } from './cleanup';

describe('AuthController & Authenticated Decorator (e2e)', () => {
  let app: INestApplication;
  let prisma: PrismaService;
  let authService: AuthService;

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

  describe('GET /auth/me', () => {
    it('should return 401 if not authenticated', () => {
      return request(app.getHttpServer() as Application)
        .get('/auth/me')
        .expect(401);
    });

    it('should return user profile if authenticated', async () => {
      // 1. Register User (properly hashes password)
      const registerResult = await authService.register({
        name: 'Test User',
        email: `testuser_${Date.now()}@computacao.ufcg.edu.br`,
        password: 'password',
        role: Role.TEACHER,
      });
      const user = registerResult.user;

      // 2. Login
      const loginResult = await authService.login(user.email, 'password');
      const token = loginResult.access_token;

      // 3. Call Protected Route
      const response = await request(app.getHttpServer() as Application)
        .get('/auth/me')
        .set('Authorization', `Bearer ${token}`)
        .expect(200);

      expect(response.body).toEqual(
        expect.objectContaining({
          id: user.id,
          email: user.email,
          role: Role.TEACHER,
        }),
      );
      expect(response.body).not.toHaveProperty('password');
    });
  });

  describe('/users/:id', () => {
    it('hides the password hash and ignores role changes', async () => {
      const { user, access_token } = await authService.register({
        name: 'Student',
        email: `student_${Date.now()}@ccc.ufcg.edu.br`,
        password: 'password',
        role: Role.STUDENT,
        deviceId: `device-${Math.random()}`,
      });
      const server = app.getHttpServer() as Application;

      const got = await request(server)
        .get(`/users/${user.id}`)
        .set('Authorization', `Bearer ${access_token}`)
        .expect(200);
      expect(got.body).not.toHaveProperty('password');

      const patched = await request(server)
        .patch(`/users/${user.id}`)
        .set('Authorization', `Bearer ${access_token}`)
        .send({ name: 'Renamed', role: Role.TEACHER })
        .expect(200);
      expect(patched.body).toMatchObject({
        name: 'Renamed',
        role: Role.STUDENT,
      });
      expect(patched.body).not.toHaveProperty('password');
    });
  });

  describe('one phone per student', () => {
    it('binds the first phone and lets a teacher release it', async () => {
      const server = app.getHttpServer() as Application;
      const stamp = Date.now();
      const email = `bound_${stamp}@ccc.ufcg.edu.br`;
      const phoneA = `phone-a-${stamp}`;
      const phoneB = `phone-b-${stamp}`;
      const student = await authService.register({
        name: 'Bound',
        email,
        password: 'password',
        role: Role.STUDENT,
        deviceId: phoneA,
      });
      const me = (token: string) =>
        request(server).get('/auth/me').set('Authorization', `Bearer ${token}`);

      await me(student.access_token).expect(200);
      await expect(authService.login(email, 'password')).rejects.toThrow(
        'Atualize o app',
      );
      await expect(
        authService.login(email, 'password', phoneB),
      ).rejects.toThrow('outro celular');
      await expect(
        authService.register({
          name: 'Other',
          email: `other_${stamp}@ccc.ufcg.edu.br`,
          password: 'password',
          role: Role.STUDENT,
          deviceId: phoneA,
        }),
      ).rejects.toThrow('outro aluno');

      const teacher = await authService.register({
        name: 'Teacher',
        email: `t_${stamp}@computacao.ufcg.edu.br`,
        password: 'password',
        role: Role.TEACHER,
      });
      const course = await prisma.course.create({
        data: { name: 'C', teacherId: teacher.user.id },
      });
      const release = () =>
        request(server)
          .delete(`/courses/${course.id}/students/${student.user.id}/device`)
          .set('Authorization', `Bearer ${teacher.access_token}`);
      await release().expect(404); // not enrolled yet
      await prisma.studentCourse.create({
        data: { studentId: student.user.id, courseId: course.id },
      });
      await release().expect(200);

      await me(student.access_token).expect(401);
      const onB = await authService.login(email, 'password', phoneB);
      await me(onB.access_token).expect(200);
      await me(student.access_token).expect(401);
    });
  });
});
