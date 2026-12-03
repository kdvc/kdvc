import { Test, TestingModule } from '@nestjs/testing';
import { ClassesService } from './classes.service';
import { PrismaService } from '../database/prisma.service';
import { UsersService } from './users.service';
import {
  NotFoundException,
  BadRequestException,
  ForbiddenException,
} from '@nestjs/common';
import { codeFor, slotAt, tokenFor } from '../utils/beacon-token';

const mockPrismaService = {
  class: {
    create: jest.fn(),
    findMany: jest.fn(),
    findUnique: jest.fn(),
    update: jest.fn(),
    delete: jest.fn(),
  },
  course: {
    findUnique: jest.fn(),
  },
  studentCourse: {
    findUnique: jest.fn(),
  },
  attendance: {
    findUnique: jest.fn(),
    create: jest.fn(),
    delete: jest.fn(),
    deleteMany: jest.fn(),
  },
  attendanceBlock: {
    findUnique: jest.fn(),
    upsert: jest.fn(),
    deleteMany: jest.fn(),
  },
  $transaction: jest.fn((ops: Promise<unknown>[]) => Promise.all(ops)),
};

const teacher = { id: 't1', role: 'TEACHER' } as any;
const ownedClass = { id: 'cl1', courseId: 'c1', course: { teacherId: 't1' } };

const mockUsersService = {
  findStudent: jest.fn(),
};

describe('ClassesService', () => {
  let service: ClassesService;
  let prisma: typeof mockPrismaService;
  let usersService: typeof mockUsersService;

  beforeEach(async () => {
    const module: TestingModule = await Test.createTestingModule({
      providers: [
        ClassesService,
        { provide: PrismaService, useValue: mockPrismaService },
        { provide: UsersService, useValue: mockUsersService },
      ],
    }).compile();

    service = module.get<ClassesService>(ClassesService);
    prisma = module.get(PrismaService);
    usersService = module.get(UsersService);
  });

  afterEach(() => {
    jest.clearAllMocks();
  });

  describe('create', () => {
    it('should create a class', async () => {
      const dto = {
        topic: 'Test Class',
        date: new Date('2023-01-01'),
        courseId: 'c1',
      };
      prisma.course.findUnique.mockResolvedValue({ teacherId: 't1' });
      prisma.class.create.mockResolvedValue({ id: '1', ...dto });

      const result = await service.create(dto, teacher);
      expect(prisma.class.create).toHaveBeenCalledWith({
        data: dto,
        include: { course: true, attendances: true },
      });
      expect(result).toEqual({ id: '1', ...dto });
    });

    it("rejects a class in another teacher's course", async () => {
      prisma.course.findUnique.mockResolvedValue({ teacherId: 't2' });
      await expect(
        service.create(
          { topic: 'x', date: new Date(), courseId: 'c1' },
          teacher,
        ),
      ).rejects.toThrow(ForbiddenException);
      expect(prisma.class.create).not.toHaveBeenCalled();
    });
  });

  describe('findAllByCourse', () => {
    it('should return classes for a course when the teacher owns it', async () => {
      prisma.course.findUnique.mockResolvedValue({ teacherId: 't1' });
      prisma.class.findMany.mockResolvedValue([{ id: '1' }]);

      const result = await service.findAllByCourse('c1', {
        id: 't1',
        role: 'TEACHER',
      } as any);

      expect(prisma.class.findMany).toHaveBeenCalledWith({
        where: { courseId: 'c1' },
        include: expect.any(Object),
      });
      expect(result).toEqual([{ id: '1' }]);
    });

    it('should throw ForbiddenException for a teacher who does not own the course', async () => {
      prisma.course.findUnique.mockResolvedValue({ teacherId: 't1' });

      await expect(
        service.findAllByCourse('c1', { id: 't2', role: 'TEACHER' } as any),
      ).rejects.toThrow(ForbiddenException);
      expect(prisma.class.findMany).not.toHaveBeenCalled();
    });

    it('should return classes for an enrolled student', async () => {
      prisma.course.findUnique.mockResolvedValue({ teacherId: 't1' });
      prisma.studentCourse.findUnique.mockResolvedValue({ id: 'enr1' });
      prisma.class.findMany.mockResolvedValue([{ id: '1' }]);

      const result = await service.findAllByCourse('c1', {
        id: 's1',
        role: 'STUDENT',
      } as any);

      expect(result).toEqual([{ id: '1' }]);
    });

    it('should throw ForbiddenException for a student who is not enrolled', async () => {
      prisma.course.findUnique.mockResolvedValue({ teacherId: 't1' });
      prisma.studentCourse.findUnique.mockResolvedValue(null);

      await expect(
        service.findAllByCourse('c1', { id: 's1', role: 'STUDENT' } as any),
      ).rejects.toThrow(ForbiddenException);
      expect(prisma.class.findMany).not.toHaveBeenCalled();
    });
  });

  describe('findOneForUser', () => {
    it('should return a class for the owning teacher', async () => {
      const classEntity = {
        id: 'cl1',
        courseId: 'c1',
        course: { teacherId: 't1' },
      };
      prisma.class.findUnique.mockResolvedValue(classEntity);

      const result = await service.findOneForUser('cl1', {
        id: 't1',
        role: 'TEACHER',
      } as any);

      expect(result).toBe(classEntity);
    });

    it('should throw ForbiddenException for a student who is not enrolled', async () => {
      prisma.class.findUnique.mockResolvedValue({
        id: 'cl1',
        courseId: 'c1',
        course: { teacherId: 't1' },
      });
      prisma.studentCourse.findUnique.mockResolvedValue(null);

      await expect(
        service.findOneForUser('cl1', { id: 's1', role: 'STUDENT' } as any),
      ).rejects.toThrow(ForbiddenException);
    });
  });

  describe('attendanceList', () => {
    it('should return the attendances of an accessible class', async () => {
      const attendances = [{ id: 'a1', studentId: 's1' }];
      prisma.class.findUnique.mockResolvedValue({
        id: 'cl1',
        courseId: 'c1',
        course: { teacherId: 't1' },
        attendances,
      });

      const result = await service.attendanceList('cl1', {
        id: 't1',
        role: 'TEACHER',
      } as any);

      expect(result).toEqual(attendances);
    });

    it('should throw NotFoundException if the class does not exist', async () => {
      prisma.class.findUnique.mockResolvedValue(null);

      await expect(
        service.attendanceList('missing', { id: 't1', role: 'TEACHER' } as any),
      ).rejects.toThrow(NotFoundException);
    });
  });

  describe('findOne', () => {
    it('should return a class if found', async () => {
      const classEntity = { id: 'cl1' };
      prisma.class.findUnique.mockResolvedValue(classEntity);

      const result = await service.findOne('cl1');
      expect(result).toBe(classEntity);
    });

    it('should throw NotFoundException if not found', async () => {
      prisma.class.findUnique.mockResolvedValue(null);
      await expect(service.findOne('cl1')).rejects.toThrow(NotFoundException);
    });
  });

  describe('update', () => {
    it('should update class if found', async () => {
      const dto = { topic: 'Updated' };
      prisma.class.findUnique.mockResolvedValue(ownedClass);
      prisma.class.update.mockResolvedValue({ id: 'cl1', ...dto });

      const result = await service.update('cl1', dto, teacher);
      expect(result).toEqual({ id: 'cl1', ...dto });
    });

    it("rejects another teacher's class", async () => {
      prisma.class.findUnique.mockResolvedValue(ownedClass);
      await expect(
        service.update('cl1', { topic: 'x' }, {
          id: 't2',
          role: 'TEACHER',
        } as any),
      ).rejects.toThrow(ForbiddenException);
      expect(prisma.class.update).not.toHaveBeenCalled();
    });

    it("rejects moving a class into another teacher's course", async () => {
      prisma.class.findUnique.mockResolvedValue(ownedClass);
      prisma.course.findUnique.mockResolvedValue({ teacherId: 't2' });
      await expect(
        service.update('cl1', { courseId: 'c2' }, teacher),
      ).rejects.toThrow(ForbiddenException);
    });
  });

  describe('remove', () => {
    it('should remove class if found', async () => {
      prisma.class.findUnique.mockResolvedValue(ownedClass);
      prisma.class.delete.mockResolvedValue({ id: 'cl1' });

      const result = await service.remove('cl1', teacher);
      expect(result).toEqual({ id: 'cl1' });
    });
  });

  describe('registerWithToken', () => {
    const secret = new Uint8Array(16).fill(3);
    const openUntil = new Date(Date.now() + 60_000);

    it('registers when the token is current', async () => {
      const token = tokenFor(secret, slotAt(Date.now())).toString('hex');
      const spy = jest
        .spyOn(service, 'registerAttendance')
        .mockResolvedValue({ id: 'att1' } as never);
      prisma.class.findUnique.mockResolvedValue({
        attendanceOpenUntil: openUntil,
        beaconSecret: secret,
      });

      await service.registerWithToken('cl1', 's1', token);
      expect(spy).toHaveBeenCalledWith('cl1', 's1');
    });

    it('rejects a missing or stale token', async () => {
      prisma.class.findUnique.mockResolvedValue({
        attendanceOpenUntil: openUntil,
        beaconSecret: secret,
      });
      await expect(service.registerWithToken('cl1', 's1')).rejects.toThrow(
        ForbiddenException,
      );
      const stale = tokenFor(secret, slotAt(Date.now()) - 3).toString('hex');
      await expect(
        service.registerWithToken('cl1', 's1', stale),
      ).rejects.toThrow(ForbiddenException);
    });

    it('rejects a student blocked by the teacher', async () => {
      const token = tokenFor(secret, slotAt(Date.now())).toString('hex');
      const spy = jest.spyOn(service, 'registerAttendance');
      prisma.class.findUnique.mockResolvedValue({
        attendanceOpenUntil: openUntil,
        beaconSecret: secret,
      });
      prisma.attendanceBlock.findUnique.mockResolvedValueOnce({
        classId: 'cl1',
      });

      await expect(
        service.registerWithToken('cl1', 's1', token),
      ).rejects.toThrow(ForbiddenException);
      expect(spy).not.toHaveBeenCalled();
    });

    it('rejects when attendance is closed', async () => {
      prisma.class.findUnique.mockResolvedValue({
        attendanceOpenUntil: null,
        beaconSecret: secret,
      });
      const token = tokenFor(secret, slotAt(Date.now())).toString('hex');
      await expect(
        service.registerWithToken('cl1', 's1', token),
      ).rejects.toThrow(ForbiddenException);
    });
  });

  describe('registerWithCode', () => {
    it('registers in the open class whose code matches', async () => {
      const secret = new Uint8Array(16).fill(9);
      const code = codeFor(tokenFor(secret, slotAt(Date.now())));
      prisma.class.findMany.mockResolvedValue([
        { id: 'other', beaconSecret: new Uint8Array(16).fill(1) },
        { id: 'cl1', beaconSecret: secret },
      ]);
      const spy = jest
        .spyOn(service, 'registerAttendance')
        .mockResolvedValue({ id: 'att1' } as never);

      await service.registerWithCode(code, 's1');
      expect(spy).toHaveBeenCalledWith('cl1', 's1');
    });

    it('rejects a student blocked by the teacher', async () => {
      const secret = new Uint8Array(16).fill(9);
      const code = codeFor(tokenFor(secret, slotAt(Date.now())));
      prisma.class.findMany.mockResolvedValue([
        { id: 'cl1', beaconSecret: secret },
      ]);
      prisma.attendanceBlock.findUnique.mockResolvedValueOnce({
        classId: 'cl1',
      });

      await expect(service.registerWithCode(code, 's1')).rejects.toThrow(
        ForbiddenException,
      );
    });

    it('rejects an unknown code', async () => {
      prisma.class.findMany.mockResolvedValue([]);
      await expect(service.registerWithCode('123456', 's1')).rejects.toThrow(
        ForbiddenException,
      );
    });
  });

  describe('registerAttendance', () => {
    it('should register attendance for enrolled student', async () => {
      const classEntity = { id: 'cl1', courseId: 'c1' };

      prisma.class.findUnique.mockResolvedValue(classEntity); // findOne
      usersService.findStudent.mockResolvedValue({ id: 's1' });
      prisma.studentCourse.findUnique.mockResolvedValue({ id: 'enr1' }); // enrollment check
      prisma.attendance.findUnique.mockResolvedValue(null); // existing attendance check
      prisma.attendance.create.mockResolvedValue({ id: 'att1' });

      const result = await service.registerAttendance('cl1', 's1');

      expect(usersService.findStudent).toHaveBeenCalledWith('s1');
      expect(prisma.attendance.create).toHaveBeenCalled();
      expect(result).toEqual({ id: 'att1' });
    });

    it('should throw BadRequestException if student is not enrolled', async () => {
      const classEntity = { id: 'cl1', courseId: 'c1' };

      prisma.class.findUnique.mockResolvedValue(classEntity);
      usersService.findStudent.mockResolvedValue({ id: 's1' });
      prisma.studentCourse.findUnique.mockResolvedValue(null); // NOT enrolled

      await expect(service.registerAttendance('cl1', 's1')).rejects.toThrow(
        BadRequestException,
      );
    });

    it('should throw BadRequestException if attendance already registered', async () => {
      const classEntity = { id: 'cl1', courseId: 'c1' };

      prisma.class.findUnique.mockResolvedValue(classEntity);
      usersService.findStudent.mockResolvedValue({ id: 's1' });
      prisma.studentCourse.findUnique.mockResolvedValue({ id: 'enr1' });
      prisma.attendance.findUnique.mockResolvedValue({ id: 'existing' }); // Already registered

      await expect(service.registerAttendance('cl1', 's1')).rejects.toThrow(
        BadRequestException,
      );
    });
  });

  describe('resolveBeacon', () => {
    it('reports registered and blocked status for the student', async () => {
      prisma.class.findUnique.mockResolvedValue({
        id: 'cl1',
        courseId: 'c1',
        topic: 'Aula',
        attendanceOpenUntil: new Date(Date.now() + 60_000),
        course: { teacherId: 't1' },
      });
      prisma.studentCourse.findUnique.mockResolvedValue({ studentId: 's1' });
      prisma.attendance.findUnique.mockResolvedValue(null);
      prisma.attendanceBlock.findUnique.mockResolvedValueOnce({
        classId: 'cl1',
      });

      const result = await service.resolveBeacon(42, {
        id: 's1',
        role: 'STUDENT',
      } as never);
      expect(result).toEqual({
        classId: 'cl1',
        courseId: 'c1',
        topic: 'Aula',
        registered: false,
        blocked: true,
      });
    });
  });

  describe('markPresentByTeacher', () => {
    it('lifts the block and registers attendance', async () => {
      const spy = jest
        .spyOn(service, 'registerAttendance')
        .mockResolvedValue({ id: 'att1' } as never);

      prisma.class.findUnique.mockResolvedValue(ownedClass);
      await service.markPresentByTeacher('cl1', 's1', teacher);
      expect(prisma.attendanceBlock.deleteMany).toHaveBeenCalledWith({
        where: { classId: 'cl1', studentId: 's1' },
      });
      expect(spy).toHaveBeenCalledWith('cl1', 's1');
    });
  });

  describe('removeAttendance', () => {
    it('removes attendance and blocks the student when asked', async () => {
      prisma.class.findUnique.mockResolvedValue(ownedClass);
      prisma.attendance.deleteMany.mockResolvedValue({ count: 1 });
      prisma.attendanceBlock.upsert.mockResolvedValue({
        classId: 'cl1',
        studentId: 's1',
      });

      const result = await service.removeAttendance('cl1', 's1', true, teacher);
      expect(prisma.attendance.deleteMany).toHaveBeenCalledWith({
        where: { classId: 'cl1', studentId: 's1' },
      });
      expect(result).toEqual({ classId: 'cl1', studentId: 's1' });
    });

    it('should remove attendance if found', async () => {
      prisma.class.findUnique.mockResolvedValue(ownedClass);
      prisma.attendance.findUnique.mockResolvedValue({ id: 'att1' });
      prisma.attendance.delete.mockResolvedValue({ id: 'att1' });

      const result = await service.removeAttendance(
        'cl1',
        's1',
        false,
        teacher,
      );
      expect(result).toEqual({ id: 'att1' });
    });

    it('should throw NotFoundException if attendance not found', async () => {
      prisma.class.findUnique.mockResolvedValue(ownedClass);
      prisma.attendance.findUnique.mockResolvedValue(null);

      await expect(
        service.removeAttendance('cl1', 's1', false, teacher),
      ).rejects.toThrow(NotFoundException);
    });
  });
});
