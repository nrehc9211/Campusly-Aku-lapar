// All Welcome / Auth texts. They come from the Figma frames (Welcome long page + Auth v2).
// Change the words here; the layout reads them.

export const ICONS = {
  users: 'M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2 M9 3a4 4 0 1 0 0 8a4 4 0 1 0 0-8 M22 21v-2a4 4 0 0 0-3-3.87 M16 3.13a4 4 0 0 1 0 7.75',
  search: 'M11 3a8 8 0 1 0 0 16a8 8 0 1 0 0-16 M21 21l-4.3-4.3',
  tag: 'M12.586 2.586A2 2 0 0 0 11.172 2H4a2 2 0 0 0-2 2v7.172a2 2 0 0 0 .586 1.414l8.704 8.704a2.426 2.426 0 0 0 3.42 0l6.58-6.58a2.426 2.426 0 0 0 0-3.42z M7.5 6.3a1.2 1.2 0 1 0 0 2.4a1.2 1.2 0 1 0 0-2.4',
  calendar: 'M5 4h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z M16 2v4 M8 2v4 M3 10h18 M8 14h3 M8 18h6',
  file: 'M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z M14 2v4a2 2 0 0 0 2 2h4 M10 9H8 M16 13H8 M16 17H8',
  chat: 'M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z M8 9h8 M8 13h5',
  spark: 'M12 3l1.9 5.6L19.5 10.5 13.9 12.4 12 18l-1.9-5.6L4.5 10.5l5.6-1.9z',
  check: 'M20 6 9 17l-5-5',
  arrow: 'M5 12h14 M12 5l7 7-7 7',
  back: 'M19 12H5 M12 19l-7-7 7-7',
  mail: 'M4 4h16a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z M22 7l-10 6L2 7',
  pin: 'M20 10c0 6-8 12-8 12s-8-6-8-12a8 8 0 0 1 16 0Z M12 7a3 3 0 1 0 0 6a3 3 0 1 0 0-6',
  bug: 'M12 20v-9 M14 7a4 4 0 0 1 4 4v3a6 6 0 0 1-12 0v-3a4 4 0 0 1 4-4z M6 13H2 M22 13h-4'
};

// Product order = Figma order. `portal` = the themed name on the galaxy hub.
export const PRODUCTS = [
  {
    key: 'teammate', num: '01', name: 'Teammate finder', portal: 'Constellation Hall', icon: 'users',
    color: '#8486FF', glow: '#5D5FEF', stars: ['#8486FF', '#C7D2FE', '#FFFFFF'],
    tile: 'Find your team', short: 'Meet people who complement your skills.',
    title: 'Find teammates who fit.',
    desc: 'See real profiles, skills and free time before you ask to join. Campus AI tells you which team fits you best – no more guessing on Instagram.',
    feats: ['Full profiles: skills, experience and free time', 'Request to join → host accepts → host confirms the team', 'AI ranks the teams that fit you best']
  },
  {
    key: 'lost', num: '02', name: 'Lost & found', portal: 'The Echo Drift', icon: 'search',
    color: '#F472B6', glow: '#D6336C', stars: ['#F472B6', '#FBCFE8', '#FFFFFF'],
    tile: 'Lost? Let’s find it.', short: 'Reconnect with the things that matter.',
    title: 'Lost? Let’s find it.',
    desc: 'Report what you lost or found with a photo, the place and the date. The owner gets it back, and honest finders can return it easily.',
    feats: ['Report lost or found items with a photo', 'Search by keyword, place and status', 'Contact the poster, then mark it returned']
  },
  {
    key: 'market', num: '03', name: 'Secondhand', portal: 'The Merchant Black Hole', icon: 'tag',
    color: '#FB923C', glow: '#EA580C', stars: ['#FB923C', '#FED7AA', '#FFFFFF'],
    tile: 'Pass it on', short: 'Buy and sell, right here on campus.',
    title: 'Pass it on.',
    desc: 'Things you no longer need – books, lamps, even food you can’t finish – go to another student at a low price instead of being wasted.',
    feats: ['List an item with a photo, price and condition', 'Pickup place on campus, no shipping', 'Mark it sold when it’s gone']
  },
  {
    key: 'spectrum', num: '04', name: 'Spectrum course', portal: 'The Orbit System', icon: 'calendar',
    color: '#60A5FA', glow: '#2563EB', stars: ['#60A5FA', '#BFDBFE', '#FFFFFF'],
    tile: 'Your semester, sorted', short: 'Courses, attendance and deadlines.',
    title: 'Your semester, sorted.',
    desc: 'Import your Spectrum timetable and keep every course, attendance record and deadline in one place – then let Campus AI plan your week.',
    feats: ['Import your Spectrum timetable (iCal)', 'Attendance warning below 80%', 'A 7-day study plan from your deadlines']
  },
  {
    key: 'resume', num: '05', name: 'Résumé builder', portal: 'Career City', icon: 'file',
    color: '#34D399', glow: '#059669', stars: ['#34D399', '#A7F3D0', '#FFFFFF'],
    tile: 'Make your next move', short: 'Turn your experience into a résumé.',
    title: 'Make your next move.',
    desc: 'Fill in your dream role, skills, education and projects. Campus AI turns them into a clean résumé you can save and edit.',
    feats: ['One clean template, saved as a Word file', 'Action verbs, short and clear', 'No achievements are invented']
  },
  {
    key: 'assistant', num: '06', name: 'Campus assistant', portal: 'The Oracle', icon: 'chat',
    color: '#C084FC', glow: '#9333EA', stars: ['#C084FC', '#E9D5FF', '#FFFFFF'],
    tile: 'Ask Campus AI', short: 'Answers about Campusly and UM.',
    title: 'Ask anything about campus.',
    desc: 'Questions about Campusly and about UM – competitions, your teams, items, deadlines and campus services. Answers come from our own data first, and general AI answers are marked.',
    feats: ['Knows your teams, posts and deadlines', '310 questions about UM and the hackathon', 'Unknown UM facts become a question ticket']
  }
];

export const HOME = {
  badge: 'A LITTLE HELP. A LOT OF POSSIBILITY.',
  title1: 'Big campus.',
  title2: 'Closer connections.',
  sub: 'Find your people, find what’s missing, and give good things a second life. Your student life, all in one place.',
  primary: 'Get started — it’s free',
  secondary: 'Log in'
};

export const PRODUCT_INTRO = {
  eyebrow: 'PRODUCT',
  title1: 'Six tools.',
  title2: 'One campus.',
  sub: 'Everything a UM student needs, in one place. Flip a card to see how it works.'
};

export const STORIES = [
  ['01', 'Teammate finder', '“Where do I find a teammate who fits?”', 'Finding a good teammate is hard. LinkedIn feels too formal and is full of other things. A post on Instagram doesn’t show anyone’s profile. And we always worried: pick someone too strong and they may not want us; pick someone too weak and we don’t learn anything. So Campusly shows skills, experience and free time first – and Campus AI explains how well you fit.', '#8486FF'],
  ['02', 'Lost & found', '“Did anyone see my bottle?”', 'Things get lost on a big campus every day. We wanted one place that helps people find what they lost – and makes it easy for honest finders to give things back.', '#F472B6'],
  ['03', 'Spectrum course', '“When is that deadline again?”', 'Courses, attendance and deadlines are spread everywhere. Campusly keeps your timetable in one place, so planning your week takes minutes, not an evening.', '#60A5FA'],
  ['04', 'Secondhand', '“It’s too good to throw away.”', 'Old books, a lamp, even food you can’t finish – things you don’t need can go to another student at a low price instead of the bin.', '#FB923C'],
  ['+', 'And a little more', 'Your calendar and a campus helper', 'Your calendar lives in your Profile: edit your own week, and others only see when you are free. Campus assistant answers questions about Campusly and about UM.', '#C084FC']
];

export const CONTACT = {
  title: 'Get in touch',
  sub: 'Questions, ideas, or found a bug? Send us a message – we read every one.',
  items: [
    ['mail', 'Message', 'Use the form, the Admin reads it'],
    ['pin', 'Find us', 'FCSIT, Universiti Malaya, Kuala Lumpur'],
    ['users', 'Team', 'WIX1002 FOP Hackathon · Track 2 · SDG 4'],
    ['bug', 'Report a problem', 'Use the form – pick “Bug”']
  ],
  topics: ['Question', 'Idea', 'Bug', 'Partnership']
};

export const AUTH = {
  login: {
    badge: 'WELCOME BACK',
    title: 'Good to see you again.',
    sub: 'Students and Admin log in here. Student ID works after it is added to your profile.',
    helper: 'Demo project – do not use your real UM password.',
    primary: 'Log in',
    secondary: 'New here? Create an account',
    demoAdmin: 'Log in as Admin (demo)'
  },
  signup: {
    badge: 'JOIN THE COMMUNITY',
    title: 'Make yourself at home.',
    sub: 'Any valid email works, e.g. name@siswa.um.edu.my or name@gmail.com.',
    helper: '(Demo: no real email is sent – the code is in output/otp_outbox.txt)',
    primary: 'Verify & create account',
    secondary: 'Already a member? Log in'
  },
  back: 'Back to see our product',
  slogans: ['Your next chapter starts with a connection.', 'A teammate. A returned keepsake. Your first internship. Campusly helps you get there.', 'STUDENT LIFE, A LITTLE MORE CONNECTED.']
};
