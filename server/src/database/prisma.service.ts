import { Injectable, OnModuleDestroy, OnModuleInit } from '@nestjs/common';
import { PrismaClient } from '../../prisma/generated/prisma/client';
import { PrismaPg } from '@prisma/adapter-pg';
import { Pool } from 'pg';

@Injectable()
export class PrismaService
  extends PrismaClient
  implements OnModuleInit, OnModuleDestroy
{
  constructor() {
    // DATABASE_URL wins, so the app and the Prisma CLI read the same setting.
    const pool = new Pool(
      process.env.DATABASE_URL
        ? { connectionString: process.env.DATABASE_URL }
        : {
            user: process.env.DB_USER || 'kdvc',
            password: process.env.DB_PASSWORD || 'kdvc',
            host: process.env.DB_HOST || 'localhost',
            port: Number(process.env.DB_PORT) || 5432,
            database: process.env.DB_NAME || 'kdvc',
          },
    );
    const adapter = new PrismaPg(pool);
    // Secrets are only ever selected explicitly (via select/omit override).
    super({
      adapter,
      omit: {
        class: { beaconSecret: true },
        user: { password: true, deviceId: true },
      },
    });
  }

  async onModuleInit() {
    await this.$connect();
  }

  async onModuleDestroy() {
    await this.$disconnect();
  }
}
