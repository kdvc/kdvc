import {
  Injectable,
  NotFoundException,
  BadRequestException,
  ForbiddenException,
} from '@nestjs/common';
import { PrismaService } from '../database/prisma.service';
import { UsersService } from './users.service';
import { CreateClassDto, UpdateClassDto } from '../dto/classes.dto';
import { User } from '../../prisma/generated/prisma/client';
import {
  SLOT_SECONDS,
  isValidCode,
  isValidToken,
  newBeaconId,
  newBeaconSecret,
} from '../utils/beacon-token';

const SESSION_DURATION_MS = 3 * 60 * 60 * 1000;
const BEACON_ID_ATTEMPTS = 5;

const ATTENDANCE_STUDENT_SELECT = {
  id: true,
  name: true,
  displayName: true,
} as const;

@Injectable()
export class ClassesService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly usersService: UsersService,
  ) {}

  async create(data: CreateClassDto, user: User) {
    await this.assertOwnsCourse(data.courseId, user);

    return this.prisma.class.create({
      data,
      include: {
        course: true,
        attendances: true,
      },
    });
  }

  async findAllByCourse(courseId: string, user: User) {
    const course = await this.prisma.course.findUnique({
      where: { id: courseId },
      select: { teacherId: true },
    });

    if (!course) {
      throw new NotFoundException(`Course with ID ${courseId} not found`);
    }

    await this.assertCourseAccess(courseId, course.teacherId, user);

    return this.prisma.class.findMany({
      where: { courseId },
      include: {
        course: true,
        attendances: {
          include: {
            student: { select: ATTENDANCE_STUDENT_SELECT },
          },
        },
        attendanceBlocks: { select: { studentId: true } },
      },
    });
  }

  async findOne(id: string) {
    const classEntity = await this.prisma.class.findUnique({
      where: { id },
      include: {
        course: true,
        attendances: {
          include: {
            student: { select: ATTENDANCE_STUDENT_SELECT },
          },
        },
        attendanceBlocks: { select: { studentId: true } },
      },
    });

    if (!classEntity) {
      throw new NotFoundException(`Class with ID ${id} not found`);
    }

    return classEntity;
  }

  async findOneForUser(id: string, user: User) {
    const classEntity = await this.findOne(id);
    await this.assertCourseAccess(
      classEntity.courseId,
      classEntity.course.teacherId,
      user,
    );
    return classEntity;
  }

  async attendanceList(id: string, user: User) {
    const classEntity = await this.findOneForUser(id, user);
    return classEntity.attendances;
  }

  private async assertOwnsCourse(courseId: string, user: User) {
    const course = await this.prisma.course.findUnique({
      where: { id: courseId },
      select: { teacherId: true },
    });
    if (!course) {
      throw new NotFoundException(`Course with ID ${courseId} not found`);
    }
    if (course.teacherId !== user.id) {
      throw new ForbiddenException('You are not the teacher of this course');
    }
  }

  private async assertCourseAccess(
    courseId: string,
    teacherId: string,
    user: User,
  ) {
    if (user.role === 'TEACHER') {
      if (teacherId !== user.id) {
        throw new ForbiddenException('You are not the teacher of this course');
      }
      return;
    }

    if (user.role === 'STUDENT') {
      const enrollment = await this.prisma.studentCourse.findUnique({
        where: {
          studentId_courseId: { studentId: user.id, courseId },
        },
      });
      if (!enrollment) {
        throw new ForbiddenException('You are not enrolled in this course');
      }
      return;
    }

    throw new ForbiddenException();
  }

  async update(id: string, data: UpdateClassDto, user: User) {
    await this.findOneForUser(id, user);
    if (data.courseId) {
      await this.assertOwnsCourse(data.courseId, user);
    }

    return this.prisma.class.update({
      where: { id },
      data,
      include: {
        course: true,
        attendances: true,
      },
    });
  }

  async remove(id: string, user: User) {
    await this.findOneForUser(id, user);

    return this.prisma.class.delete({
      where: { id },
    });
  }

  /**
   * Opens attendance for a class and hands the teacher's phone what it needs
   * to broadcast rotating tokens. Only the course's teacher gets the secret.
   */
  async startSession(id: string, user: User) {
    const classEntity = await this.findOneForUser(id, user);
    const now = Date.now();

    let beacon = await this.prisma.class.findUnique({
      where: { id },
      select: { beaconId: true, beaconSecret: true },
    });

    for (
      let attempt = 0;
      !beacon?.beaconId || !beacon.beaconSecret;
      attempt++
    ) {
      if (attempt >= BEACON_ID_ATTEMPTS) {
        throw new BadRequestException('Could not allocate a beacon id');
      }
      try {
        beacon = await this.prisma.class.update({
          where: { id },
          data: { beaconId: newBeaconId(), beaconSecret: newBeaconSecret() },
          select: { beaconId: true, beaconSecret: true },
        });
      } catch {
        // beaconId collision (unique index); retry with another random id
      }
    }

    await this.prisma.class.update({
      where: { id },
      data: { attendanceOpenUntil: new Date(now + SESSION_DURATION_MS) },
    });

    return {
      classId: classEntity.id,
      beaconId: beacon.beaconId,
      secret: Buffer.from(beacon.beaconSecret).toString('base64'),
      slotSeconds: SLOT_SECONDS,
      serverTime: now,
    };
  }

  async stopSession(id: string, user: User) {
    await this.findOneForUser(id, user);
    await this.prisma.class.update({
      where: { id },
      data: { attendanceOpenUntil: null },
    });
    return { classId: id, open: false };
  }

  /** Resolves a beacon heard over BLE into the class it belongs to. */
  async resolveBeacon(beaconId: number, user: User) {
    const classEntity = await this.prisma.class.findUnique({
      where: { beaconId },
      include: { course: { select: { teacherId: true } } },
    });
    if (!classEntity || !this.isOpen(classEntity.attendanceOpenUntil)) {
      throw new NotFoundException('No open class for this beacon');
    }
    await this.assertCourseAccess(
      classEntity.courseId,
      classEntity.course.teacherId,
      user,
    );
    const key = {
      classId_studentId: { classId: classEntity.id, studentId: user.id },
    };
    const [attendance, block] = await Promise.all([
      this.prisma.attendance.findUnique({ where: key }),
      this.prisma.attendanceBlock.findUnique({ where: key }),
    ]);
    return {
      classId: classEntity.id,
      courseId: classEntity.courseId,
      topic: classEntity.topic,
      registered: attendance != null,
      blocked: block != null,
    };
  }

  /** Student self-registration: requires the current BLE token. */
  async registerWithToken(classId: string, studentId: string, token?: string) {
    const secret = await this.openSessionSecret(classId);
    if (!token || !isValidToken(secret, token)) {
      throw new ForbiddenException(
        'Invalid or expired token. Stay near the teacher and try again.',
      );
    }
    await this.assertNotBlocked(classId, studentId);
    return this.registerAttendance(classId, studentId);
  }

  /** Student self-registration with the 6-digit code shown in class. */
  async registerWithCode(code: string, studentId: string) {
    const now = Date.now();
    const openClasses = await this.prisma.class.findMany({
      where: {
        attendanceOpenUntil: { gt: new Date(now) },
        course: { students: { some: { studentId } } },
      },
      select: { id: true, beaconSecret: true },
    });
    const match = openClasses.find(
      (c) => c.beaconSecret && isValidCode(c.beaconSecret, code, now),
    );
    if (!match) {
      throw new ForbiddenException('Invalid or expired code');
    }
    await this.assertNotBlocked(match.id, studentId);
    return this.registerAttendance(match.id, studentId);
  }

  private async assertNotBlocked(classId: string, studentId: string) {
    const block = await this.prisma.attendanceBlock.findUnique({
      where: { classId_studentId: { classId, studentId } },
    });
    if (block) {
      throw new ForbiddenException(
        'The teacher removed your attendance for this class',
      );
    }
  }

  /** Teacher marks a student present, lifting any block on them. */
  async markPresentByTeacher(classId: string, studentId: string, user: User) {
    await this.findOneForUser(classId, user);
    await this.prisma.attendanceBlock.deleteMany({
      where: { classId, studentId },
    });
    return this.registerAttendance(classId, studentId);
  }

  private async openSessionSecret(classId: string): Promise<Uint8Array> {
    const classEntity = await this.prisma.class.findUnique({
      where: { id: classId },
      select: { attendanceOpenUntil: true, beaconSecret: true },
    });
    if (!classEntity) {
      throw new NotFoundException(`Class with ID ${classId} not found`);
    }
    if (
      !classEntity.beaconSecret ||
      !this.isOpen(classEntity.attendanceOpenUntil)
    ) {
      throw new ForbiddenException('Attendance is not open for this class');
    }
    return classEntity.beaconSecret;
  }

  private isOpen(openUntil: Date | null): boolean {
    return openUntil != null && openUntil.getTime() > Date.now();
  }

  async registerAttendance(classId: string, studentId: string) {
    // Verify class exists
    const classEntity = await this.findOne(classId);

    // Verify student exists and has STUDENT role
    await this.usersService.findStudent(studentId);

    // Verify student is enrolled in the course
    const enrollment = await this.prisma.studentCourse.findUnique({
      where: {
        studentId_courseId: {
          studentId,
          courseId: classEntity.courseId,
        },
      },
    });

    if (!enrollment) {
      throw new BadRequestException(
        `Student with ID ${studentId} is not enrolled in the course for this class`,
      );
    }

    // Check if attendance already registered
    const existingAttendance = await this.prisma.attendance.findUnique({
      where: {
        classId_studentId: {
          classId,
          studentId,
        },
      },
    });

    if (existingAttendance) {
      throw new BadRequestException(
        'Attendance already registered for this student in this class',
      );
    }

    return this.prisma.attendance.create({
      data: {
        classId,
        studentId,
      },
      include: {
        student: { select: ATTENDANCE_STUDENT_SELECT },
        class: true,
      },
    });
  }

  /**
   * Removes a student's attendance. With [block], the student also can't
   * register again in this class until the teacher marks them present.
   */
  async removeAttendance(
    classId: string,
    studentId: string,
    block: boolean,
    user: User,
  ) {
    await this.findOneForUser(classId, user);

    if (block) {
      const key = { classId_studentId: { classId, studentId } };
      const [, attendanceBlock] = await this.prisma.$transaction([
        this.prisma.attendance.deleteMany({ where: { classId, studentId } }),
        this.prisma.attendanceBlock.upsert({
          where: key,
          create: { classId, studentId },
          update: {},
        }),
      ]);
      return attendanceBlock;
    }

    const attendance = await this.prisma.attendance.findUnique({
      where: {
        classId_studentId: {
          classId,
          studentId,
        },
      },
    });

    if (!attendance) {
      throw new NotFoundException(
        'Attendance not found for this student in this class',
      );
    }

    return this.prisma.attendance.delete({
      where: {
        classId_studentId: {
          classId,
          studentId,
        },
      },
    });
  }
}
