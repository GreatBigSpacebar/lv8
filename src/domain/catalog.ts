import { Badge, Certificate } from './types';

export const CERTIFICATE_CATALOG: Certificate[] = [
  {
    code: 'EC-FND-101',
    name: 'Public Service Orientation & Ethics',
    description:
      'Foundational induction covering Eastern Cape Department of Education governance, public administration standards, and learner safeguarding responsibilities.',
    prerequisites: [],
  },
  {
    code: 'EC-DIG-102',
    name: 'Digital Classroom Literacy',
    description:
      'Practical integration of core productivity suites, digital lesson planning, and offline-resilient classroom technologies for educators.',
    prerequisites: [],
  },
  {
    code: 'EC-CUR-201',
    name: 'CAPS Assessment Moderation',
    description:
      'Structured techniques for designing, calibrating, and moderating school-based assessments in alignment with national curriculum policy.',
    prerequisites: ['EC-FND-101'],
  },
  {
    code: 'EC-LED-202',
    name: 'Circuit Instructional Leadership',
    description:
      'Data-informed school improvement planning, teacher coaching cycles, and circuit-level instructional oversight.',
    prerequisites: ['EC-FND-101', 'EC-CUR-201'],
  },
  {
    code: 'EC-INC-203',
    name: 'Inclusive Education & SIAS Implementation',
    description:
      'Applying Screening, Identification, Assessment, and Support protocols to accommodate diverse learning needs across mainstream and special schools.',
    prerequisites: ['EC-FND-101'],
  },
  {
    code: 'EC-DIG-301',
    name: 'Blended Learning Programme Design',
    description:
      'Designing multi-term hybrid professional development pathways with formative checkpoints for rural and urban districts.',
    prerequisites: ['EC-DIG-102', 'EC-CUR-201'],
  },
];

export const BADGE_CATALOG: Badge[] = [
  {
    name: 'SACE Verified Educator',
    category: 'Compliance',
    description: 'Confirmed active South African Council for Educators registration linked to profile.',
  },
  {
    name: 'District Mentor',
    category: 'Leadership',
    description: 'Completed peer coaching assignments across at least two schools in an education district.',
  },
  {
    name: 'Assessment Moderator',
    category: 'Curriculum',
    description: 'Participated in provincial or circuit-level moderation panels for senior phase or FET subjects.',
  },
  {
    name: 'Digital Champion',
    category: 'Technology',
    description: 'Facilitated digital literacy workshops supporting educators in adopting blended tools.',
  },
  {
    name: 'Inclusive Practice Advocate',
    category: 'Support',
    description: 'Documented SIAS accommodation plans improving learner retention and classroom participation.',
  },
  {
    name: 'Data Stewardship',
    category: 'Administration',
    description: 'Maintained verified EMIS, attendance, and personnel records with complete accuracy.',
  },
];

export function findCertificate(code: string): Certificate | undefined {
  return CERTIFICATE_CATALOG.find((c) => c.code === code);
}

export function findBadge(name: string): Badge | undefined {
  return BADGE_CATALOG.find((b) => b.name === name);
}
